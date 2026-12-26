package com.edushare.notification.listener;

import com.edushare.note.event.ContentReviewResultEvent;
import com.edushare.notification.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 审核结果通知：AI/人工审核给出结论后，给内容作者生成站内信+系统推送。
 * 事件类在 note 模块，notification 依赖 note，无循环依赖。
 */
@Component
public class ContentReviewResultListener {
    private static final Logger log = LoggerFactory.getLogger(ContentReviewResultListener.class);
    private final NotificationService notificationService;

    public ContentReviewResultListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onResult(ContentReviewResultEvent event) {
        try {
            notificationService.onReviewResult(event.getAuthorId(), event.getBizId(),
                    event.getTitle(), event.getDecision(), event.getReason());
            log.info("审核结果通知已生成: type={} bizId={} decision={} authorId={}",
                    event.getType(), event.getBizId(), event.getDecision(), event.getAuthorId());
        } catch (Exception e) {
            log.warn("审核结果通知生成失败，不影响审核: bizId={}", event.getBizId(), e);
        }
    }
}
