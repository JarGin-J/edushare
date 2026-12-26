package com.edushare.note.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** 学习资料表 edu_material */
@Data
@TableName("edu_material")
public class EduMaterial {
    @TableId(type = IdType.AUTO) private Long id;
    @TableField("offering_id") private Long offeringId;
    @TableField("uploader_id") private Long uploaderId;
    private String title;
    @TableField("file_id") private Long fileId;
    private String visibility;
    @TableField("audit_status") private String auditStatus;
    @TableField("created_at") private LocalDateTime createdAt;
}
