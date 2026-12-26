package com.edushare.notification.listener;

import com.edushare.system.dto.CertificationResultEvent;
import com.edushare.notification.service.NotificationService;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** 学校认证状态通知：审核中 / 认证成功 / 认证驳回均生成站内信+系统推送。 */
@Component
public class CertificationResultListener {
    private final NotificationService notificationService;

    public CertificationResultListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onResult(CertificationResultEvent event) {
        try {
            notificationService.onCertificationResult(event.getUserId(), event.getStatus(), event.getReason());
        } catch (Exception ignored) {
            // 通知失败不影响认证主流程
        }
    }
}
