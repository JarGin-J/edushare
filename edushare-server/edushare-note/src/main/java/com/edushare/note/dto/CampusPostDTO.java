package com.edushare.note.dto;

import lombok.Data;

import java.util.List;

/** 校园圈帖子列表项（含作者信息与派生字段） */
@Data
public class CampusPostDTO {

    private Long id;
    private Long userId;
    private Long schoolId;
    private String content;
    private String title;
    private List<String> imageUrls;
    private String visibility;
    private Integer likeCount;
    private Integer commentCount;
    /** ISO 时间字符串 */
    private String createdAt;
    private String authorNickname;
    private String authorAvatar;
    /** 点赞本轮简化，恒为 false */
    private Boolean isLiked;
}
