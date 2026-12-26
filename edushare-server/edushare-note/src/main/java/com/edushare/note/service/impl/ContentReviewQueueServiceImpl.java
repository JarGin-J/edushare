package com.edushare.note.service.impl;

import com.edushare.note.dto.ContentReviewItem;
import com.edushare.note.service.ContentReviewQueueService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Redis 审核队列实现：StringRedisTemplate + ZSet（score=提交时间戳毫秒）。
 * 默认关闭（edushare.content-review.redis.enabled=false），未启用或无 Redis 时静默降级，业务链路不受影响。
 */
@Service
public class ContentReviewQueueServiceImpl implements ContentReviewQueueService {

    private static final Logger log = LoggerFactory.getLogger(ContentReviewQueueServiceImpl.class);
    private static final String KEY = "edushare:content-review:pending";

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final boolean enabled;

    public ContentReviewQueueServiceImpl(
            StringRedisTemplate redis,
            ObjectMapper objectMapper,
            @Value("${edushare.content-review.redis.enabled:false}") boolean enabled) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.enabled = enabled;
    }

    @Override
    public boolean enabled() { return enabled; }

    @Override
    public void enqueue(ContentReviewItem item) {
        if (!enabled || item == null) return;
        try {
            String json = objectMapper.writeValueAsString(item);
            double score = item.getSubmittedAt() == null
                    ? System.currentTimeMillis()
                    : item.getSubmittedAt().atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
            redis.opsForZSet().add(KEY, json, score);
        } catch (Exception e) {
            log.warn("内容审核队列入队失败（不影响发布）：{}", e.getMessage());
        }
    }

    @Override
    public List<ContentReviewItem> list(int page, int size) {
        if (!enabled) return new ArrayList<>();
        try {
            long start = Math.max(0, (long) (Math.max(page, 1) - 1) * Math.max(size, 1));
            long end = start + Math.max(size, 1) - 1;
            // ZREVRANGEBYSCORE +inf -inf 按 score 倒序
            Set<ZSetOperations.TypedTuple<String>> tuples =
                    redis.opsForZSet().reverseRangeWithScores(KEY, start, end);
            List<ContentReviewItem> result = new ArrayList<>();
            if (tuples == null) return result;
            for (ZSetOperations.TypedTuple<String> t : tuples) {
                if (t.getValue() == null) continue;
                try {
                    result.add(objectMapper.readValue(t.getValue(), ContentReviewItem.class));
                } catch (JsonProcessingException e) {
                    log.warn("解析审核队列项失败：{}", e.getMessage());
                }
            }
            return result;
        } catch (Exception e) {
            log.warn("读取审核队列失败：{}", e.getMessage());
            return new ArrayList<>();
        }
    }

    @Override
    public long size() {
        if (!enabled) return 0;
        try {
            Long n = redis.opsForZSet().zCard(KEY);
            return n == null ? 0 : n;
        } catch (Exception e) {
            log.warn("统计审核队列失败：{}", e.getMessage());
            return 0;
        }
    }

    @Override
    public void remove(String type, Long bizId) {
        if (!enabled || type == null || bizId == null) return;
        try {
            Set<String> all = redis.opsForZSet().range(KEY, 0, -1);
            if (all == null) return;
            for (String json : all) {
                try {
                    ContentReviewItem item = objectMapper.readValue(json, ContentReviewItem.class);
                    if (type.equals(item.getType()) && bizId.equals(item.getBizId())) {
                        redis.opsForZSet().remove(KEY, json);
                        break;
                    }
                } catch (JsonProcessingException ignore) {
                    // 跳过脏数据
                }
            }
        } catch (Exception e) {
            log.warn("审核队列出队失败：{}", e.getMessage());
        }
    }
}
