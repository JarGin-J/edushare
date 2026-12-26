package com.edushare.feature.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edushare.domain.model.CampusPost
import com.edushare.domain.repository.AuthRepository
import com.edushare.domain.repository.CampusRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CampusCircleState(
    val posts: List<CampusPost> = emptyList(),
    val onlySchool: Boolean = true,
    val draft: String = "",
    val loading: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val canPost: Boolean = false,   // 是否认证用户（可发帖）
    val mineOnly: Boolean = false   // 仅看自己发布的帖子
)

/** 校园圈 ViewModel：列表 + 发帖 + 删除本人帖 */
@HiltViewModel
class CampusCircleViewModel @Inject constructor(
    private val campusRepository: CampusRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(CampusCircleState())
    val state: StateFlow<CampusCircleState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val certified = authRepository.currentUser().getOrNull()?.certStatus == "CERTIFIED"
            _state.value = _state.value.copy(canPost = certified)
        }
        loadPosts()
    }

    fun loadPosts(onlySchool: Boolean = _state.value.onlySchool, mineOnly: Boolean = _state.value.mineOnly) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null, onlySchool = onlySchool, mineOnly = mineOnly)
            campusRepository.listPosts(onlySchool, 1, 50, mineOnly)
                .onSuccess { _state.value = _state.value.copy(posts = it.records, loading = false) }
                .onFailure {
                    _state.value = _state.value.copy(
                        loading = false,
                        error = com.edushare.core.common.ErrorMessages.userMessage(it, "加载校园圈失败")
                    )
                }
        }
    }

    fun setDraft(value: String) { _state.value = _state.value.copy(draft = value) }

    fun publish() {
        val content = _state.value.draft.trim()
        if (content.isBlank()) return
        viewModelScope.launch {
            campusRepository.createPost(content, emptyList(), "SCHOOL")
                .onSuccess {
                    _state.value = _state.value.copy(draft = "", message = "发布成功")
                    loadPosts()
                }
                .onFailure {
                    _state.value = _state.value.copy(
                        error = com.edushare.core.common.ErrorMessages.userMessage(it, "发布失败")
                    )
                }
        }
    }

    fun deletePost(id: Long) {
        viewModelScope.launch {
            campusRepository.deletePost(id)
                .onSuccess { loadPosts() }
                .onFailure {
                    _state.value = _state.value.copy(
                        error = com.edushare.core.common.ErrorMessages.userMessage(it, "删除失败")
                    )
                }
        }
    }

    fun clearMessage() { _state.value = _state.value.copy(message = null, error = null) }
}
