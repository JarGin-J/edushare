package com.edushare.notification.listener;

import com.edushare.notification.service.NotificationService;
import com.edushare.system.dto.AvatarReviewResultEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** 头像 AI 审核结果通知：写入站内信并经 SSE 实时推送给用户。 */
@Component
public class AvatarReviewResultListener {
    private final NotificationService notificationService;

    public AvatarReviewResultListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onResult(AvatarReviewResultEvent event) {
        try {
            notificationService.onAvatarReviewResult(event.getUserId(), event.getDecision(), event.getReason());
        } catch (Exception ignored) {
        }
    }
}
