package com.edushare.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 用户操作日志 sys_operation_log（登录/改密/发帖等操作留痕） */
@Data
@TableName("sys_operation_log")
public class SysOperationLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("user_id")
    private Long userId;
    private String username;
    /** 模块：认证 / 笔记 / 校园圈 等 */
    private String module;
    /** 操作功能：登录 / 修改密码 / 发布笔记 / 发布校园帖 等 */
    private String operation;
    /** 1 成功 / 0 失败 */
    private Integer success;
    private String ip;
    private String detail;
    @TableField("created_at")
    private LocalDateTime createdAt;
}
