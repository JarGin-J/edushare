package com.edushare.note.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 校园圈帖子表 campus_post（独立表，不改动现有笔记/评论/关注体系）。
 * imageUrls 以 JSON 字符串形式存储，JSON 解析由 Service 层用 ObjectMapper 完成。
 */
@Data
@TableName("campus_post")
public class CampusPost {

    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("user_id")
    private Long userId;
    @TableField("school_id")
    private Long schoolId;
    private String content;
    /** 帖子标题，可选；列名 title 由 MyBatis-Plus 驼峰映射隐含 */
    private String title;
    /** JSON 字符串，如 ["url1","url2"] */
    @TableField("image_urls")
    private String imageUrls;
    /** SCHOOL=本校可见 ALL=全校园可见 */
    private String visibility;
    /** 审核状态：PENDING 待审 / APPROVED 通过 / REJECTED 驳回（审核队列关闭时新帖直接 APPROVED） */
    @TableField("audit_status")
    private String auditStatus;
    @TableField("like_count")
    private Integer likeCount;
    @TableField("comment_count")
    private Integer commentCount;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
