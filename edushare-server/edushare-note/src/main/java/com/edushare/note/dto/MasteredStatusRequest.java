package com.edushare.note.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** 掌握状态设置请求：status ∈ NONE / MASTERED / UNMASTERED */
@Data
public class MasteredStatusRequest {
    @NotBlank(message = "掌握状态不能为空")
    private String status;
}
