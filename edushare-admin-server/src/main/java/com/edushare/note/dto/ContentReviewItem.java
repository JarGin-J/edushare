package com.edushare.note.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** Redis 待审核内容项：笔记分享 / 校园帖，B 端审核工作台的数据源 */
@Data
public class ContentReviewItem {
    /** NOTE_SHARE 笔记分享 / CAMPUS_POST 校园帖 */
    private String type;
    /** 业务主体 ID（笔记 ID 或帖子 ID） */
    private Long bizId;
    private Long authorId;
    private String authorName;
    private String title;
    private String content;
    private List<String> imageUrls;
    private String visibility;
    private LocalDateTime submittedAt;
}
