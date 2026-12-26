package com.edushare.note.dto;

import lombok.Data;

/** B 端审核队列操作请求 */
@Data
public class ReviewQueueActionRequest {
    private String type;
    private Long bizId;
    /** 审核结论：APPROVED / REJECTED */
    private String decision;
}
