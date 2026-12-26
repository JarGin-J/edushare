package com.edushare.system.controller;

import com.edushare.common.page.PageResult;
import com.edushare.common.response.Result;
import com.edushare.security.context.LoginUserContext;
import com.edushare.system.dto.OperationLogDTO;
import com.edushare.system.service.OperationLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

/** 用户本人操作记录接口 */
@Tag(name = "操作记录", description = "本人登录/改密/发帖等操作日志")
@RestController
@RequestMapping("/api/v1/operation-log")
public class OperationLogController {

    private final OperationLogService operationLogService;

    public OperationLogController(OperationLogService operationLogService) {
        this.operationLogService = operationLogService;
    }

    @Operation(summary = "我的操作记录（分页）")
    @GetMapping("/mine")
    public Result<PageResult<OperationLogDTO>> mine(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.ok(operationLogService.listMine(LoginUserContext.getUserId(), page, size));
    }
}
