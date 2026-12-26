package com.edushare.ai.service;

import com.edushare.ai.provider.AiProvider;
import com.edushare.note.dto.ContentReviewItem;
import com.edushare.note.entity.CampusPost;
import com.edushare.note.entity.EduNote;
import com.edushare.note.event.ContentReviewRequestedEvent;
import com.edushare.note.event.ContentReviewResultEvent;
import com.edushare.note.event.NoteApprovedEvent;
import com.edushare.note.mapper.CampusPostMapper;
import com.edushare.note.mapper.EduNoteMapper;
import com.edushare.note.service.ContentReviewQueueService;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.SysUserMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * UGC AI 优先自动审核。
 *
 * 发布链路（笔记分享 / 校园帖）只发布 {@link ContentReviewRequestedEvent}，
 * 本监听器在源事务提交后异步执行 AI 判定：
 * - PASS    → 直接置 APPROVED，笔记额外发布 NoteApprovedEvent 触发知识入库与关注者通知；
 * - REJECT  → 直接置 REJECTED，不再进人工队列；
 * - MANUAL_REVIEW / 异常 → 才送入 Redis 人工审核队列交 B 端；队列未启用时兜底放行，
 *   避免内容永远停留在 PENDING 不可见。
 */
@Component
public class UgcAutoReviewService {

    private static final Logger log = LoggerFactory.getLogger(UgcAutoReviewService.class);
    private static final String TYPE_NOTE = "NOTE_SHARE";
    private static final String TYPE_POST = "CAMPUS_POST";
    private static final String ST_PENDING = "PENDING";
    private static final String ST_APPROVED = "APPROVED";
    private static final String ST_REJECTED = "REJECTED";

    private final EduNoteMapper noteMapper;
    private final CampusPostMapper campusPostMapper;
    private final SysUserMapper userMapper;
    private final ContentReviewQueueService reviewQueueService;
    private final ApplicationEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    @Autowired(required = false)
    private AiProvider aiProvider;

    public UgcAutoReviewService(EduNoteMapper noteMapper,
                                CampusPostMapper campusPostMapper,
                                SysUserMapper userMapper,
                                ContentReviewQueueService reviewQueueService,
                                ApplicationEventPublisher eventPublisher,
                                ObjectMapper objectMapper) {
        this.noteMapper = noteMapper;
        this.campusPostMapper = campusPostMapper;
        this.userMapper = userMapper;
        this.reviewQueueService = reviewQueueService;
        this.eventPublisher = eventPublisher;
        this.objectMapper = objectMapper;
    }

    @Async
    // AFTER_COMMIT 时原事务已结束，审核写库需独立新事务；
    // Spring 6.1 要求 @TransactionalEventListener 方法上的 @Transactional 必须为 REQUIRES_NEW/NOT_SUPPORTED
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void review(ContentReviewRequestedEvent event) {
        if (event == null || event.getBizId() == null) {
            return;
        }
        String type = event.getType();
        Long bizId = event.getBizId();

        String context = loadContext(type, bizId);
        if (context == null) {
            log.warn("UGC 自动审核跳过：内容不存在 type={} bizId={}", type, bizId);
            return;
        }

        String decision = "MANUAL_REVIEW";
        String reason;
        if (aiProvider == null) {
            reason = "AI 提供者未配置";
        } else {
            try {
                String question = "请判断以下内容是否适合公开展示。"
                        + "仅返回 PASS（合规）、REJECT（含违法违规/辱骂/广告等）或 MANUAL_REVIEW（无法判断）三者之一，"
                        + "并在第二行给出简短理由。\n内容：\n" + context;
                String answer = aiProvider.chat(context, Collections.emptyList(), question);
                String[] parsed = parseDecision(answer);
                decision = parsed[0];
                reason = parsed[1];
            } catch (Exception e) {
                reason = "AI 调用异常：" + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
                log.warn("UGC AI 审核异常，转人工：{}", reason);
            }
        }

        log.info("UGC AI 自动审核结论：type={} bizId={} decision={} reason={}", type, bizId, decision, reason);
        if ("PASS".equals(decision)) {
            approve(type, bizId);
        } else if ("REJECT".equals(decision)) {
            reject(type, bizId);
        } else {
            toManualOrApprove(type, bizId);
        }
    }

    private String loadContext(String type, Long bizId) {
        if (TYPE_NOTE.equals(type)) {
            EduNote note = noteMapper.selectById(bizId);
            if (note == null) {
                return null;
            }
            return (StringUtils.hasText(note.getTitle()) ? note.getTitle() + "\n" : "")
                    + String.valueOf(note.getContent());
        } else if (TYPE_POST.equals(type)) {
            CampusPost post = campusPostMapper.selectById(bizId);
            if (post == null) {
                return null;
            }
            return (StringUtils.hasText(post.getTitle()) ? post.getTitle() + "\n" : "")
                    + String.valueOf(post.getContent());
        }
        return null;
    }

    /** 返回 [decision, reason]，判定顺序 REJECT 优先，避免混合文本误判为 PASS。 */
    private String[] parseDecision(String answer) {
        if (!StringUtils.hasText(answer)) {
            return new String[]{"MANUAL_REVIEW", "AI 未返回结果"};
        }
        String text = answer.trim();
        String upper = text.toUpperCase();
        String decision;
        if (upper.contains("REJECT")) {
            decision = "REJECT";
        } else if (upper.contains("PASS")) {
            decision = "PASS";
        } else {
            decision = "MANUAL_REVIEW";
        }
        String reason;
        String[] lines = text.split("\\R", 2);
        if (lines.length > 1 && StringUtils.hasText(lines[1])) {
            reason = lines[1].trim();
        } else {
            reason = "AI 预审核结果：" + decision;
        }
        return new String[]{decision, reason};
    }

    private void approve(String type, Long bizId) {
        if (TYPE_NOTE.equals(type)) {
            EduNote note = noteMapper.selectById(bizId);
            if (note == null) {
                return;
            }
            note.setAuditStatus(ST_APPROVED);
            note.setUpdatedAt(LocalDateTime.now());
            noteMapper.updateById(note);
            // 触发知识入库与关注者通知（AFTER_COMMIT 监听）
            eventPublisher.publishEvent(new NoteApprovedEvent(bizId));
            // 给作者本人发审核结果通知
            eventPublisher.publishEvent(new ContentReviewResultEvent(TYPE_NOTE, bizId, note.getUserId(), note.getTitle(), ST_APPROVED, null));
        } else if (TYPE_POST.equals(type)) {
            CampusPost post = campusPostMapper.selectById(bizId);
            if (post == null) {
                return;
            }
            post.setAuditStatus(ST_APPROVED);
            post.setUpdatedAt(LocalDateTime.now());
            campusPostMapper.updateById(post);
            eventPublisher.publishEvent(new ContentReviewResultEvent(TYPE_POST, bizId, post.getUserId(), post.getTitle(), ST_APPROVED, null));
        }
    }

    private void reject(String type, Long bizId) {
        if (TYPE_NOTE.equals(type)) {
            EduNote note = noteMapper.selectById(bizId);
            if (note == null) {
                return;
            }
            note.setAuditStatus(ST_REJECTED);
            note.setUpdatedAt(LocalDateTime.now());
            noteMapper.updateById(note);
            eventPublisher.publishEvent(new ContentReviewResultEvent(TYPE_NOTE, bizId, note.getUserId(), note.getTitle(), ST_REJECTED, null));
        } else if (TYPE_POST.equals(type)) {
            CampusPost post = campusPostMapper.selectById(bizId);
            if (post == null) {
                return;
            }
            post.setAuditStatus(ST_REJECTED);
            post.setUpdatedAt(LocalDateTime.now());
            campusPostMapper.updateById(post);
            eventPublisher.publishEvent(new ContentReviewResultEvent(TYPE_POST, bizId, post.getUserId(), post.getTitle(), ST_REJECTED, null));
        }
    }

    /** AI 判不准：优先送人工队列；队列未启用或入队失败时兜底放行，保证内容状态确定。 */
    private void toManualOrApprove(String type, Long bizId) {
        if (reviewQueueService.enabled()) {
            try {
                ContentReviewItem item = new ContentReviewItem();
                item.setType(type);
                item.setBizId(bizId);
                SysUser author;
                if (TYPE_NOTE.equals(type)) {
                    EduNote note = noteMapper.selectById(bizId);
                    if (note == null) {
                        return;
                    }
                    item.setAuthorId(note.getUserId());
                    item.setTitle(note.getTitle());
                    item.setContent(note.getContent());
                    item.setVisibility(note.getVisibility());
                    author = userMapper.selectById(note.getUserId());
                } else {
                    CampusPost post = campusPostMapper.selectById(bizId);
                    if (post == null) {
                        return;
                    }
                    item.setAuthorId(post.getUserId());
                    item.setTitle(post.getTitle());
                    item.setContent(post.getContent());
                    item.setVisibility(post.getVisibility());
                    author = userMapper.selectById(post.getUserId());
                    try {
                        item.setImageUrls(objectMapper.readValue(
                                post.getImageUrls() == null ? "[]" : post.getImageUrls(),
                                new TypeReference<List<String>>() {}));
                    } catch (Exception ignore) {
                        item.setImageUrls(new ArrayList<>());
                    }
                }
                item.setAuthorName(author == null ? null : author.getNickname());
                item.setSubmittedAt(LocalDateTime.now());
                reviewQueueService.enqueue(item);
                log.info("UGC 转人工审核队列：type={} bizId={}", type, bizId);
                return;
            } catch (Exception e) {
                log.warn("UGC 转人工队列失败，兜底放行：{}", e.getMessage());
            }
        }
        approve(type, bizId);
    }
}
