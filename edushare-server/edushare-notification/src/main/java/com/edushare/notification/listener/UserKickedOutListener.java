package com.edushare.notification.listener;

import com.edushare.notification.service.NotificationService;
import com.edushare.system.dto.UserKickedOutEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** 单端在线挤下线通知：把系统消息写入站内信并 SSE 推送给被挤掉的设备。 */
@Component
public class UserKickedOutListener {
    private final NotificationService notificationService;

    public UserKickedOutListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onKickedOut(UserKickedOutEvent event) {
        try {
            notificationService.onKickedOut(event.getUserId(), event.getUsername(),
                    event.getPlatform(), event.getIp(), event.getKickTime(), event.getReason(),
                    event.getOldSessionId());
        } catch (Exception ignored) {
        }
    }
}
