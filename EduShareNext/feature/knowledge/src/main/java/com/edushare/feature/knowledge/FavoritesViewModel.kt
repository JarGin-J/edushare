package com.edushare.feature.knowledge

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edushare.domain.model.Favorite
import com.edushare.domain.model.FavoriteCandidate
import com.edushare.domain.model.FavoriteItem
import com.edushare.domain.repository.FavoriteRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 可见性筛选：null 全部 / PRIVATE / PUBLIC / SHARED */
data class FavoritesState(
    val favorites: List<Favorite> = emptyList(),
    val filter: String? = null,
    /** 当前进入的收藏夹详情（null=首页列表） */
    val openedId: Long? = null,
    val items: List<FavoriteItem> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    // ---- 分享弹窗 ----
    val shareTarget: Favorite? = null,
    val candidates: List<FavoriteCandidate> = emptyList(),
    val shareVisibility: String = "PRIVATE",
    val sharePermission: String = "VIEW",
    val selectedUserIds: Set<Long> = emptySet()
)

/**
 * 收藏夹（合集）管理：
 *  - 首页：展示我创建的 + 别人共享的，可按可见性筛选，点击进详情
 *  - 详情：条目置顶/移除，创建者可设可见性/共享权限，VIEW 用户只读
 */
@HiltViewModel
class FavoritesViewModel @Inject constructor(
    private val repository: FavoriteRepository
) : ViewModel() {

    private val _state = MutableStateFlow(FavoritesState())
    val state: StateFlow<FavoritesState> = _state.asStateFlow()

    init { load() }

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            repository.listFavorites(_state.value.filter)
                .onSuccess { list -> _state.value = _state.value.copy(favorites = list, loading = false) }
                .onFailure { _state.value = _state.value.copy(loading = false, error = com.edushare.core.common.ErrorMessages.userMessage(it, "加载收藏夹失败")) }
        }
    }

    fun setFilter(filter: String?) {
        _state.value = _state.value.copy(filter = filter)
        load()
    }

    /** 进入收藏夹详情 */
    fun open(id: Long) {
        _state.value = _state.value.copy(openedId = id)
        loadItems(id)
    }

    /** 返回收藏夹首页 */
    fun backToList() {
        _state.value = _state.value.copy(openedId = null, items = emptyList())
        load()
    }

    private fun loadItems(id: Long) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            repository.listItems(id)
                .onSuccess { _state.value = _state.value.copy(items = it, loading = false) }
                .onFailure { _state.value = _state.value.copy(loading = false, error = com.edushare.core.common.ErrorMessages.userMessage(it, "加载条目失败")) }
        }
    }

    fun create(name: String, description: String? = null, visibility: String = "PRIVATE") {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createFavorite(name.trim(), description, visibility)
                .onSuccess { _state.value = _state.value.copy(message = "已新建收藏夹"); load() }
                .onFailure { _state.value = _state.value.copy(error = com.edushare.core.common.ErrorMessages.userMessage(it, "新建失败")) }
        }
    }

    fun rename(id: Long, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.updateFavorite(id, name.trim(), null, null)
                .onSuccess { _state.value = _state.value.copy(message = "已重命名"); load() }
                .onFailure { _state.value = _state.value.copy(error = com.edushare.core.common.ErrorMessages.userMessage(it, "重命名失败")) }
        }
    }

    fun delete(id: Long) {
        if (_state.value.favorites.firstOrNull { it.id == id }?.isDefault == 1) {
            _state.value = _state.value.copy(message = "默认收藏夹不能删除")
            return
        }
        viewModelScope.launch {
            repository.deleteFavorite(id)
                .onSuccess {
                    _state.value = _state.value.copy(message = "已删除收藏夹", openedId = null)
                    load()
                }
                .onFailure { _state.value = _state.value.copy(error = com.edushare.core.common.ErrorMessages.userMessage(it, "删除失败")) }
        }
    }

    // ---- 分享设置 ----
    fun openShare(target: Favorite) {
        _state.value = _state.value.copy(
            shareTarget = target,
            shareVisibility = target.visibility,
            sharePermission = "VIEW",
            selectedUserIds = emptySet()
        )
        viewModelScope.launch {
            repository.candidateUsers(target.id)
                .onSuccess { _state.value = _state.value.copy(candidates = it) }
                .onFailure { _state.value = _state.value.copy(error = com.edushare.core.common.ErrorMessages.userMessage(it, "加载候选用户失败")) }
        }
    }

    fun closeShare() { _state.value = _state.value.copy(shareTarget = null) }

    fun setShareVisibility(v: String) { _state.value = _state.value.copy(shareVisibility = v) }
    fun setSharePermission(p: String) { _state.value = _state.value.copy(sharePermission = p) }
    fun toggleCandidate(userId: Long) {
        val cur = _state.value.selectedUserIds
        _state.value = _state.value.copy(
            selectedUserIds = if (cur.contains(userId)) cur - userId else cur + userId
        )
    }

    fun saveShare() {
        val target = _state.value.shareTarget ?: return
        val vis = _state.value.shareVisibility
        val ids = if (vis == "SHARED") _state.value.selectedUserIds.toList() else emptyList()
        val perm = _state.value.sharePermission
        viewModelScope.launch {
            repository.shareFavorite(target.id, vis, ids, perm)
                .onSuccess {
                    _state.value = _state.value.copy(message = "分享设置已保存", shareTarget = null)
                    load()
                }
                .onFailure { _state.value = _state.value.copy(error = com.edushare.core.common.ErrorMessages.userMessage(it, "分享设置失败")) }
        }
    }

    // ---- 条目操作 ----
    fun togglePin(item: FavoriteItem) {
        val fid = _state.value.openedId ?: return
        viewModelScope.launch {
            repository.toggleItemPin(fid, item.itemId, !item.pinned)
                .onSuccess { loadItems(fid) }
                .onFailure { _state.value = _state.value.copy(error = com.edushare.core.common.ErrorMessages.userMessage(it, "置顶失败")) }
        }
    }

    fun remove(item: FavoriteItem) {
        val fid = _state.value.openedId ?: return
        viewModelScope.launch {
            repository.removeItem(fid, item.itemType, item.itemId)
                .onSuccess { _state.value = _state.value.copy(message = "已移除"); loadItems(fid) }
                .onFailure { _state.value = _state.value.copy(error = com.edushare.core.common.ErrorMessages.userMessage(it, "移除失败")) }
        }
    }

    fun clearMessage() { _state.value = _state.value.copy(message = null) }
}
