package com.edushare.ai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.edushare.ai.entity.AiGeneratedContent;
import com.edushare.ai.mapper.AiGeneratedContentMapper;
import com.edushare.ai.service.AiContentCacheService;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;

/** 通用 AI 生成内容缓存实现（DB 持久化，进程重启不丢失）。 */
@Service
public class AiContentCacheServiceImpl implements AiContentCacheService {

    private final AiGeneratedContentMapper mapper;

    public AiContentCacheServiceImpl(AiGeneratedContentMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public String get(String contentKey) {
        if (contentKey == null || contentKey.isBlank()) {
            return null;
        }
        try {
            AiGeneratedContent row = mapper.selectOne(new LambdaQueryWrapper<AiGeneratedContent>()
                    .eq(AiGeneratedContent::getContentKey, contentKey)
                    .last("LIMIT 1"));
            if (row == null) {
                return null;
            }
            // 命中即累计复用次数（统计省下的 token），失败不影响主流程
            try {
                mapper.update(null, new LambdaUpdateWrapper<AiGeneratedContent>()
                        .eq(AiGeneratedContent::getId, row.getId())
                        .setSql("hit_count = hit_count + 1"));
            } catch (Exception ignored) {
                // 计数失败不影响缓存命中返回
            }
            return row.getContentJson();
        } catch (Exception e) {
            // 缓存查询失败视为未命中，主流程仍会调 AI（降级不中断）
            return null;
        }
    }

    @Override
    public void put(String scene, String contentKey, String contentJson, String modelName, String modelVersion) {
        if (contentKey == null || contentKey.isBlank() || contentJson == null) {
            return;
        }
        try {
            AiGeneratedContent row = new AiGeneratedContent();
            row.setContentKey(contentKey);
            row.setScene(scene);
            row.setContentJson(contentJson);
            row.setModelName(modelName);
            row.setModelVersion(modelVersion);
            row.setHitCount(0);
            row.setCreatedAt(LocalDateTime.now());
            row.setUpdatedAt(LocalDateTime.now());
            mapper.insert(row);
        } catch (Exception ignored) {
            // 唯一键冲突（并发下已被其它线程写入）或写入失败，均忽略：缓存只是优化
        }
    }

    @Override
    public String fingerprint(String... parts) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            StringBuilder raw = new StringBuilder();
            if (parts != null) {
                for (String p : parts) {
                    raw.append(p == null ? "" : p).append('\u0001'); // 分隔符避免拼接歧义
                }
            }
            byte[] digest = md.digest(raw.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(64);
            for (byte b : digest) {
                String h = Integer.toHexString(b & 0xFF);
                if (h.length() < 2) hex.append('0');
                hex.append(h);
            }
            return hex.toString();
        } catch (Exception e) {
            // 理论不会发生；降级用原始拼接的 hash，保证不抛异常
            return String.valueOf(String.join("|", parts == null ? new String[0] : parts).hashCode());
        }
    }
}
