package com.edushare.system.service.impl;

import com.edushare.ocr.config.OcrProperties;
import com.edushare.system.dto.AvatarReviewRequestedEvent;
import com.edushare.system.dto.AvatarReviewResultEvent;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.SysUserMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.reactive.function.client.WebClient;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

/**
 * 头像 AI 视觉审核：通过后才写入 sys_user.avatar，未通过或无法判断时不入库并通知用户。
 * 复用 edushare.ocr.api 的视觉模型配置；审核失败只影响头像，不影响其他业务。
 */
@Service
public class AvatarAutoReviewService {

    private static final Logger log = LoggerFactory.getLogger(AvatarAutoReviewService.class);

    private final OcrProperties props;
    private final SysUserMapper userMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    public AvatarAutoReviewService(OcrProperties props, SysUserMapper userMapper,
                                   ApplicationEventPublisher eventPublisher, ObjectMapper objectMapper) {
        this.props = props;
        this.userMapper = userMapper;
        this.eventPublisher = eventPublisher;
        this.objectMapper = objectMapper;
    }

    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void review(AvatarReviewRequestedEvent event) {
        if (event == null || event.getUserId() == null || event.getImageUrl() == null || event.getImageUrl().isBlank()) return;
        String decision = "REJECTED";
        String reason = "头像 AI 审核未通过，请更换图片";
        try {
            String answer = callVision(event.getImageUrl());
            String upper = answer == null ? "" : answer.trim().toUpperCase();
            if (upper.contains("PASS")) {
                SysUser user = new SysUser();
                user.setId(event.getUserId());
                user.setAvatar(event.getImageUrl());
                userMapper.updateById(user);
                decision = "APPROVED";
                reason = null;
            } else if (upper.contains("REJECT")) {
                reason = extractReason(answer, "头像含违规或不适宜内容");
            } else {
                reason = "AI 无法确认头像是否合规，请更换更清晰的头像";
            }
        } catch (Exception e) {
            log.warn("头像 AI 审核异常，未入库: userId={}", event.getUserId(), e);
            reason = "头像 AI 审核服务暂不可用，请稍后重试";
        }
        log.info("头像 AI 审核结论: userId={} decision={} reason={}", event.getUserId(), decision, reason);
        eventPublisher.publishEvent(new AvatarReviewResultEvent(event.getUserId(), decision, reason));
    }

    private String callVision(String imageUrl) throws Exception {
        if (!props.isApiEnabled() || props.getApiKey() == null || props.getApiKey().isBlank()
                || props.getApiBaseUrl() == null || props.getApiBaseUrl().isBlank()) {
            throw new IllegalStateException("视觉 AI 未配置");
        }
        String base = props.getApiBaseUrl().trim();
        while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        String uri = base.endsWith("/chat/completions") ? base : base + "/chat/completions";
        var root = objectMapper.createObjectNode();
        root.put("model", props.getApiModel());
        root.put("stream", false);
        var messages = root.putArray("messages");
        var sys = messages.addObject();
        sys.put("role", "system");
        sys.put("content", "你是社区头像内容审核助手。仅判断头像是否适合公开展示（色情、暴力、违法、辱骂、广告、政治敏感、恐怖血腥等均不合规）。只输出 PASS 或 REJECT；若 REJECT，在第二行给出简短中文理由。不输出其他内容。");
        var user = messages.addObject();
        user.put("role", "user");
        var content = user.putArray("content");
        var textPart = content.addObject();
        textPart.put("type", "text");
        textPart.put("text", "请审核这张头像图片是否适合公开展示，仅输出 PASS 或 REJECT。");
        var imgPart = content.addObject();
        imgPart.put("type", "image_url");
        var imageNode = imgPart.putObject("image_url");
        imageNode.put("url", imageUrl);
        WebClient client = WebClient.builder().build();
        String response = client.post().uri(uri)
                .header("Authorization", "Bearer " + props.getApiKey())
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .bodyValue(objectMapper.writeValueAsString(root))
                .retrieve().bodyToMono(String.class)
                .timeout(Duration.ofSeconds(Math.max(10, props.getApiTimeoutSeconds())))
                .block();
        if (response == null || response.isBlank()) throw new IllegalStateException("视觉 AI 返回空响应");
        JsonNode choices = objectMapper.readTree(response).path("choices");
        JsonNode contentNode = choices.path(0).path("message").path("content");
        if (contentNode.isArray()) {
            StringBuilder sb = new StringBuilder();
            for (JsonNode part : contentNode) {
                if ("text".equals(part.path("type").asText())) sb.append(part.path("text").asText());
            }
            return sb.toString();
        }
        return contentNode.asText();
    }

    private String extractReason(String answer, String fallback) {
        if (answer == null) return fallback;
        String[] lines = answer.trim().split("\\R", 2);
        return lines.length > 1 && !lines[1].trim().isEmpty() ? lines[1].trim() : fallback;
    }
}
