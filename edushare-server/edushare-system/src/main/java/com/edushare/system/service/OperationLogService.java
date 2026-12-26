package com.edushare.system.service;

import com.edushare.common.page.PageResult;
import com.edushare.system.dto.OperationLogDTO;

public interface OperationLogService {

    /** 记录一条操作日志（IP 自动从请求上下文解析，日志失败不影响业务） */
    void record(Long userId, String username, String module, String operation, boolean success, String detail);

    /** 分页查询本人操作记录 */
    PageResult<OperationLogDTO> listMine(Long userId, int page, int size);
}
