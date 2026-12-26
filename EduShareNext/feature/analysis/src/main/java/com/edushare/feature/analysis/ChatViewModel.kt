package com.edushare.feature.analysis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edushare.domain.model.ChatMessage
import com.edushare.domain.model.ChatSession
import com.edushare.domain.model.AiContentSummary
import com.edushare.domain.repository.ChatRepository
import com.edushare.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** AI 学习问答状态（阶段七） */
data class ChatState(
    val session: ChatSession? = null,
    val messages: List<ChatMessage> = emptyList(),
    val draft: String = "",
    val sending: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
    val contentSummary: AiContentSummary? = null,   // AI 生成内容归纳
    val summaryExpanded: Boolean = false,           // 归纳卡是否展开
    val sessions: List<ChatSession> = emptyList(),  // 历史问答会话列表
    val showHistory: Boolean = false                // 是否展开历史会话面板
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val chatRepository: ChatRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ChatState())
    val state: StateFlow<ChatState> = _state.asStateFlow()

    /** 打开会话：同 contextType+contextId 复用已有会话 */
    fun open(contextType: String, contextId: Long) {
        loadContentSummary()
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            chatRepository.openSession(contextType, contextId)
                .onSuccess { session ->
                    _state.value = _state.value.copy(session = session)
                    loadMessages(session.id)
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(loading = false, error = com.edushare.core.common.ErrorMessages.userMessage(e, "打开会话失败"))
                }
        }
    }

    /** 加载历史会话列表并展开面板 */
    fun toggleHistory() {
        val willShow = !_state.value.showHistory
        _state.value = _state.value.copy(showHistory = willShow)
        if (willShow) loadSessions()
    }

    /** 拉取历史会话列表 */
    private fun loadSessions() {
        viewModelScope.launch {
            chatRepository.listSessions()
                .onSuccess { _state.value = _state.value.copy(sessions = it) }
                .onFailure { /* 历史列表加载失败不影响对话 */ }
        }
    }

    /** 按 sessionId 打开指定历史会话并加载消息 */
    fun openSessionById(sessionId: Long) {
        val target = _state.value.sessions.firstOrNull { it.id == sessionId } ?: return
        _state.value = _state.value.copy(
            session = target, showHistory = false, loading = true, error = null, messages = emptyList()
        )
        loadMessages(sessionId)
    }

    /** 加载 AI 生成内容归纳（失败静默，不影响对话） */
    fun loadContentSummary() {
        viewModelScope.launch {
            chatRepository.contentSummary()
                .onSuccess { _state.value = _state.value.copy(contentSummary = it) }
                .onFailure { /* 归纳加载失败不影响对话主流程 */ }
        }
    }

    fun toggleSummary() {
        _state.value = _state.value.copy(summaryExpanded = !_state.value.summaryExpanded)
    }

    private fun loadMessages(sessionId: Long) {
        viewModelScope.launch {
            chatRepository.listMessages(sessionId)
                .onSuccess { msgs ->
                    _state.value = _state.value.copy(messages = msgs, loading = false)
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(loading = false, error = com.edushare.core.common.ErrorMessages.userMessage(e, "加载消息失败"))
                }
        }
    }

    fun setDraft(value: String) {
        _state.value = _state.value.copy(draft = value)
    }

    /** 快捷提问：直接把问题作为草稿发送 */
    fun askQuick(question: String) {
        _state.value = _state.value.copy(draft = question)
        send()
    }

    fun send() {
        val session = _state.value.session ?: return
        val question = _state.value.draft.trim()
        if (question.isBlank() || _state.value.sending) return
        _state.value = _state.value.copy(
            sending = true, error = null, draft = "",
            // 乐观追加用户消息
            messages = _state.value.messages + ChatMessage(role = "USER", content = question)
        )
        viewModelScope.launch {
            chatRepository.send(session.id, question)
                .onSuccess { (userContent, answer) ->
                    _state.value = _state.value.copy(
                        sending = false,
                        messages = _state.value.messages + ChatMessage(role = "ASSISTANT", content = answer)
                    )
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(
                        sending = false,
                        error = com.edushare.core.common.ErrorMessages.userMessage(e, "发送失败"),
                        // 回滚乐观消息
                        messages = _state.value.messages.filterNot { it.role == "USER" && it.content == question }
                    )
                }
        }
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }
}
