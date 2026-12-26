package com.edushare.note.dto;

import lombok.Data;

/** 校园圈评论项（含作者昵称/头像，支持楼中楼） */
@Data
public class CampusCommentDTO {
    private Long id;
    private Long postId;
    private Long userId;
    private Long parentId;
    private String content;
    /** 评论图片 URL（webp 压缩小文件） */
    private String imageUrl;
    /** ISO 时间字符串 */
    private String createdAt;
    private String authorNickname;
    private String authorAvatar;
}
