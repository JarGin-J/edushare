package com.edushare.feature.knowledge

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edushare.domain.model.Favorite
import com.edushare.domain.model.KnowledgeItem
import com.edushare.domain.model.Note
import com.edushare.domain.repository.FavoriteRepository
import com.edushare.domain.repository.KnowledgeRepository
import com.edushare.domain.repository.NoteRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 知识条目分组：按课程聚合，课程内置顶优先。 */
data class CourseGroup(val courseId: Long, val courseName: String, val items: List<KnowledgeItem>)

data class KnowledgeState(
    val keyword: String = "",
    val results: List<KnowledgeItem> = emptyList(),
    val groups: List<CourseGroup> = emptyList(),
    val detail: KnowledgeItem? = null,
    val related: List<KnowledgeItem> = emptyList(),
    val favorites: List<Favorite> = emptyList(),
    /** 当前 Tab：0 知识库（已入库） / 1 我的笔记（含私有/待审核） */
    val tab: Int = 0,
    val myNotes: List<Note> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

/**
 * 知识库 ViewModel：全局列表 + 按课程分组、三位置置顶、收藏到合集。
 */
@HiltViewModel
class KnowledgeViewModel @Inject constructor(
    private val repository: KnowledgeRepository,
    private val favoriteRepository: FavoriteRepository,
    private val noteRepository: NoteRepository
) : ViewModel() {

    private val _state = MutableStateFlow(KnowledgeState())
    val state: StateFlow<KnowledgeState> = _state.asStateFlow()

    init {
        search()
        loadFavorites()
    }

    fun setKeyword(value: String) { _state.value = _state.value.copy(keyword = value) }

    fun setTab(tab: Int) {
        _state.value = _state.value.copy(tab = tab, error = null)
        if (tab == 1) loadMyNotes() else search()
    }

    /** 我的笔记：作者自己的笔记（含私有/待审核）通过 GET /notes/search 可见 */
    fun loadMyNotes() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            noteRepository.refreshNotes(null, _state.value.keyword.ifBlank { null })
                .onSuccess { _state.value = _state.value.copy(myNotes = it, loading = false) }
                .onFailure { _state.value = _state.value.copy(loading = false, error = com.edushare.core.common.ErrorMessages.userMessage(it, "加载我的笔记失败")) }
        }
    }

    fun search() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            repository.search(_state.value.keyword.ifBlank { null })
                .onSuccess { list ->
                    _state.value = _state.value.copy(
                        results = list, groups = groupByCourse(list), loading = false
                    )
                }
                .onFailure { _state.value = _state.value.copy(loading = false, error = com.edushare.core.common.ErrorMessages.userMessage(it, "知识库检索失败")) }
        }
    }

    private fun groupByCourse(list: List<KnowledgeItem>): List<CourseGroup> {
        return list.groupBy { it.courseId ?: -1L }
            .map { (cid, items) ->
                CourseGroup(
                    courseId = cid,
                    courseName = items.firstNotNullOfOrNull { it.courseName?.takeIf { n -> n.isNotBlank() } }
                        ?: if (cid == -1L) "未分类" else "课程 $cid",
                    // 课程内置顶的排前（全局检索已按 pin_global/pin_course 排序，这里保持相对顺序）
                    items = items.sortedByDescending { it.pinCourse }
                )
            }
            .sortedByDescending { group -> group.items.any { it.pinGlobal } }
    }

    fun openDetail(item: KnowledgeItem) {
        _state.value = _state.value.copy(detail = item, related = emptyList(), error = null)
        item.knowledgePointId?.let { kpId ->
            viewModelScope.launch {
                repository.related(kpId)
                    .onSuccess { _state.value = _state.value.copy(related = it.filterNot { r -> r.id == item.id }) }
                    .onFailure { _state.value = _state.value.copy(error = com.edushare.core.common.ErrorMessages.userMessage(it, "加载关联知识点失败")) }
            }
        }
    }

    fun closeDetail() { _state.value = _state.value.copy(detail = null, related = emptyList(), error = null) }

    fun clearMessage() { _state.value = _state.value.copy(message = null) }

    /** 知识置顶：scope=GLOBAL 知识库 / COURSE 课程内。 */
    fun togglePin(item: KnowledgeItem, scope: String) {
        val pinned = if (scope == "GLOBAL") !item.pinGlobal else !item.pinCourse
        viewModelScope.launch {
            repository.setPin(item.id, scope, pinned)
                .onSuccess { _state.value = _state.value.copy(message = if (pinned) "已置顶" else "已取消置顶"); search() }
                .onFailure { _state.value = _state.value.copy(error = com.edushare.core.common.ErrorMessages.userMessage(it, "置顶失败")) }
        }
    }

    fun loadFavorites() {
        viewModelScope.launch {
            favoriteRepository.listFavorites()
                .onSuccess { _state.value = _state.value.copy(favorites = it) }
                .onFailure { _state.value = _state.value.copy(error = com.edushare.core.common.ErrorMessages.userMessage(it, "加载收藏夹失败")) }
        }
    }

    fun addToFavorite(favoriteId: Long, item: KnowledgeItem) {
        viewModelScope.launch {
            favoriteRepository.addItem(favoriteId, "KNOWLEDGE", item.id, item.title)
                .onSuccess { _state.value = _state.value.copy(message = "已加入收藏夹") }
                .onFailure { _state.value = _state.value.copy(error = com.edushare.core.common.ErrorMessages.userMessage(it, "收藏失败")) }
        }
    }

    /** 新建收藏夹并把当前条目加入。 */
    fun createFavoriteAndAdd(name: String, item: KnowledgeItem) {
        viewModelScope.launch {
            favoriteRepository.createFavorite(name)
                .onSuccess { fav ->
                    favoriteRepository.addItem(fav.id, "KNOWLEDGE", item.id, item.title)
                        .onSuccess { _state.value = _state.value.copy(message = "已新建收藏夹并收藏") }
                        .onFailure { _state.value = _state.value.copy(error = com.edushare.core.common.ErrorMessages.userMessage(it, "收藏失败")) }
                    loadFavorites()
                }
                .onFailure { _state.value = _state.value.copy(error = com.edushare.core.common.ErrorMessages.userMessage(it, "新建收藏夹失败")) }
        }
    }
}
