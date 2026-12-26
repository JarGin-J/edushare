package com.edushare.note.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 合规审计记录表 sys_audit_record（复用已有物理表，记录审核动作） */
@Data
@TableName("sys_audit_record")
public class SysAuditRecord {

    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("biz_type")
    private String bizType;
    @TableField("biz_id")
    private Long bizId;
    @TableField("operator_id")
    private Long operatorId;
    /** MANUAL 人工 / SYSTEM 系统 / AI 智能 */
    private String source;
    private String action;
    private String detail;
    @TableField("created_at")
    private LocalDateTime createdAt;
}
