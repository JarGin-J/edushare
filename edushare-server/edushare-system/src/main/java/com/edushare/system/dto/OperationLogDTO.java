package com.edushare.system.dto;

import lombok.Data;

import java.time.LocalDateTime;

/** 操作日志返回体 */
@Data
public class OperationLogDTO {
    private Long id;
    private String module;
    private String operation;
    private Boolean success;
    private String ip;
    private String detail;
    private LocalDateTime createdAt;
}
