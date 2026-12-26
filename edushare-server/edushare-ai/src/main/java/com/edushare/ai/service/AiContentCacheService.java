package com.edushare.ai.service;

/**
 * 通用 AI 生成内容缓存服务。
 * 相同内容指纹命中即复用，避免同一内容多次请求 AI 消耗 token。
 * 场景：NOTE_ANALYZE / AI_CHAT / REPORT_DIAGNOSIS。
 */
public interface AiContentCacheService {

    /** 查缓存：命中返回内容 JSON 并把 hit_count+1；未命中返回 null。 */
    String get(String contentKey);

    /** 写缓存：靠 content_key 唯一键去重，已存在则忽略。 */
    void put(String scene, String contentKey, String contentJson, String modelName, String modelVersion);

    /** 计算内容指纹（SHA-256，取前 64 位十六进制）；入参顺序敏感。 */
    String fingerprint(String... parts);
}
