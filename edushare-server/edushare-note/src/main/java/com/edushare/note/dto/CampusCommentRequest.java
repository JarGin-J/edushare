package com.edushare.note.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** POST /api/v1/campus/posts/{id}/comments 添加校园圈评论 */
@Data
public class CampusCommentRequest {
    private String content;
    /** 可选：父评论 ID，为 NULL 时表示顶层评论 */
    private Long parentId;
    /** 可选：评论图片 URL（已压缩为 webp 小文件） */
    private String imageUrl;
}
