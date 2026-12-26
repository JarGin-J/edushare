package com.edushare.app.userhome

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edushare.domain.model.Favorite
import com.edushare.domain.model.Note
import com.edushare.domain.model.SocialUser
import com.edushare.domain.repository.AuthRepository
import com.edushare.domain.repository.FavoriteRepository
import com.edushare.domain.repository.NoteRepository
import com.edushare.domain.repository.UserSocialRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 用户主页状态：他人公开资料 + 发布的笔记 + 公开收藏夹 */
data class UserHomeState(
    val loading: Boolean = true,
    val user: SocialUser? = null,
    val notes: List<Note> = emptyList(),
    val favorites: List<Favorite> = emptyList(),
    val following: Boolean = false,
    val isSelf: Boolean = false
)

/** 他人主页 ViewModel：查看某用户发布的公开笔记与公开收藏夹（只读，不改业务数据）。 */
@HiltViewModel
class UserHomeViewModel @Inject constructor(
    private val userSocialRepository: UserSocialRepository,
    private val noteRepository: NoteRepository,
    private val favoriteRepository: FavoriteRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(UserHomeState())
    val state: StateFlow<UserHomeState> = _state.asStateFlow()

    private var userId: Long = 0L

    fun load(id: Long) {
        userId = id
        viewModelScope.launch {
            _state.value = UserHomeState()
            val selfDeferred = async { authRepository.currentUser().getOrNull()?.id }
            val user = userSocialRepository.publicProfile(id).getOrNull()
            val selfId = selfDeferred.await()
            val isSelf = selfId != null && selfId == id
            _state.value = _state.value.copy(loading = false, user = user, isSelf = isSelf)
            noteRepository.notesByAuthor(id).onSuccess { notes ->
                _state.value = _state.value.copy(notes = notes)
            }
            favoriteRepository.publicFavoritesByUser(id).onSuccess { favs ->
                _state.value = _state.value.copy(favorites = favs)
            }
            if (!isSelf) {
                userSocialRepository.isFollowing(id).onSuccess { following ->
                    _state.value = _state.value.copy(following = following)
                }
            }
        }
    }

    fun toggleFollow() {
        if (userId == 0L || _state.value.isSelf) return
        val wasFollowing = _state.value.following
        _state.value = _state.value.copy(following = !wasFollowing)
        viewModelScope.launch {
            val result = if (wasFollowing) userSocialRepository.unfollow(userId)
            else userSocialRepository.follow(userId)
            if (result.isFailure) _state.value = _state.value.copy(following = wasFollowing)
        }
    }

    /** 笔记点赞 / 取消点赞：乐观更新，失败回滚，真实调用 POST/DELETE notes/{id}/like。 */
    fun toggleLike(noteId: Long) {
        val current = _state.value.notes.firstOrNull { it.id == noteId } ?: return
        val willLike = !current.liked
        val delta = if (willLike) 1L else -1L
        fun apply(liked: Boolean, d: Long) = _state.value.notes.map { n ->
            if (n.id == noteId) n.copy(liked = liked, likeCount = (n.likeCount + d).coerceAtLeast(0L)) else n
        }
        _state.value = _state.value.copy(notes = apply(willLike, delta))
        viewModelScope.launch {
            val result = if (willLike) noteRepository.like(noteId) else noteRepository.unlike(noteId)
            if (result.isFailure) {
                _state.value = _state.value.copy(notes = apply(!willLike, -delta))
            }
        }
    }
}
