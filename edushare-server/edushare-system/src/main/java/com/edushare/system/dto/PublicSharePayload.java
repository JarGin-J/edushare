package com.edushare.system.dto;

import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

/** App 分享到 Web 的公开只读快照：仅包含已公开且过审的内容，不含账号与私有数据。 */
@Data
public class PublicSharePayload {
    /** NOTE 笔记 / CAMPUS_POST 校园帖子 */
    private String type;
    private Long id;
    private String title;
    private String content;
    private List<String> imageUrls;
    private List<String> topics;
    private String authorName;
    private String authorAvatar;
    private String courseName;
    private Integer likeCount;
    private Integer commentCount;
    private LocalDateTime createdAt;
}
