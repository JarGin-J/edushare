package com.edushare.ai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.edushare.ai.entity.AiContentRecord;
import com.edushare.ai.mapper.AiContentRecordMapper;
import com.edushare.ai.service.AiContentRecordService;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 生成内容用户维度记录服务实现（V9）。
 * 记录与归纳查询均 try-catch 降级，不向主流程抛异常。
 */
@Service
public class AiContentRecordServiceImpl implements AiContentRecordService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final int SUMMARY_SCAN_LIMIT = 200;
    private static final int RECENT_LIMIT = 10;
    private static final int CONTENT_SUMMARY_MAX = 80;

    private final AiContentRecordMapper mapper;

    public AiContentRecordServiceImpl(AiContentRecordMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void record(Long userId, String scene, String title, String contentSummary, String modelName) {
        try {
            AiContentRecord entity = new AiContentRecord();
            entity.setUserId(userId);
            entity.setScene(scene);
            entity.setTitle(title);
            entity.setContentSummary(contentSummary);
            entity.setModelName(modelName);
            entity.setCreatedAt(java.time.LocalDateTime.now());
            mapper.insert(entity);
        } catch (Exception ignored) {
            // 记录失败不影响主 AI 流程
        }
    }

    @Override
    public Map<String, Object> summary(Long userId) {
        try {
            List<AiContentRecord> rows = mapper.selectList(new LambdaQueryWrapper<AiContentRecord>()
                    .eq(AiContentRecord::getUserId, userId)
                    .orderByDesc(AiContentRecord::getCreatedAt)
                    .last("LIMIT " + SUMMARY_SCAN_LIMIT));
            if (rows == null) {
                rows = Collections.emptyList();
            }

            Map<String, Integer> counts = new LinkedHashMap<>();
            for (AiContentRecord row : rows) {
                String scene = row.getScene() == null ? "UNKNOWN" : row.getScene();
                counts.merge(scene, 1, Integer::sum);
            }

            List<Map<String, Object>> recent = new ArrayList<>();
            for (AiContentRecord row : rows) {
                if (recent.size() >= RECENT_LIMIT) {
                    break;
                }
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("scene", row.getScene());
                item.put("title", row.getTitle());
                item.put("contentSummary", clip(row.getContentSummary(), CONTENT_SUMMARY_MAX));
                item.put("modelName", row.getModelName());
                item.put("createdAt", row.getCreatedAt() == null ? null : row.getCreatedAt().format(FMT));
                recent.add(item);
            }

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("counts", counts);
            result.put("recent", recent);
            result.put("total", rows.size());
            return result;
        } catch (Exception ignored) {
            // 归纳查询失败降级为空 Map
            return new LinkedHashMap<>();
        }
    }

    /** 字符串截取，null 原样返回，控制摘要长度 */
    private static String clip(String text, int max) {
        if (text == null) {
            return null;
        }
        return text.length() > max ? text.substring(0, max) : text;
    }
}
