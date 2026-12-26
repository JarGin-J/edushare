package com.edushare.ai.service;

import com.edushare.ai.dto.ChatMessageDto;
import com.edushare.ai.dto.ChatSendResponse;
import com.edushare.ai.dto.ChatSessionDto;

import java.util.List;

/** AI 学习问答服务（阶段七） */
public interface AiChatService {
    /** 会话列表（当前用户，按更新时间倒序） */
    List<ChatSessionDto> listSessions(Long userId);
    /** 创建或复用会话：同 contextType+contextId 复用已有会话 */
    ChatSessionDto openSession(Long userId, String contextType, Long contextId, String title);
    /** 会话消息列表（按时间正序） */
    List<ChatMessageDto> listMessages(Long userId, Long sessionId);
    /** 发送问题：存 USER 消息 → 调 AI → 存 ASSISTANT 消息，返回回答 */
    ChatSendResponse send(Long userId, Long sessionId, String question);
    /** 删除会话及其消息 */
    void deleteSession(Long userId, Long sessionId);
}
