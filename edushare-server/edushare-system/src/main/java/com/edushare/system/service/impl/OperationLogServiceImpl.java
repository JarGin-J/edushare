package com.edushare.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.edushare.common.page.PageResult;
import com.edushare.system.dto.OperationLogDTO;
import com.edushare.system.entity.SysOperationLog;
import com.edushare.system.mapper.SysOperationLogMapper;
import com.edushare.system.service.OperationLogService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/** 用户操作日志实现：写入失败静默吞掉，绝不因日志中断业务 */
@Service
public class OperationLogServiceImpl implements OperationLogService {

    private final SysOperationLogMapper mapper;

    public OperationLogServiceImpl(SysOperationLogMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(Long userId, String username, String module, String operation, boolean success, String detail) {
        try {
            SysOperationLog log = new SysOperationLog();
            log.setUserId(userId);
            log.setUsername(username);
            log.setModule(module);
            log.setOperation(operation);
            log.setSuccess(success ? 1 : 0);
            log.setIp(resolveIp());
            if (detail != null && detail.length() > 500) {
                detail = detail.substring(0, 500);
            }
            log.setDetail(detail);
            log.setCreatedAt(LocalDateTime.now());
            mapper.insert(log);
        } catch (Exception ignore) {
            // 操作日志为非核心链路，写入失败不影响主业务
        }
    }

    /** 解析客户端 IP：优先代理头，回落 remoteAddr */
    private String resolveIp() {
        try {
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs == null) return "unknown";
            HttpServletRequest req = attrs.getRequest();
            String ip = req.getHeader("X-Forwarded-For");
            if (ip == null || ip.isBlank()) ip = req.getHeader("X-Real-IP");
            if (ip == null || ip.isBlank()) ip = req.getRemoteAddr();
            if (ip != null && ip.contains(",")) ip = ip.split(",")[0].trim();
            return (ip == null || ip.isBlank()) ? "unknown" : ip;
        } catch (Exception e) {
            return "unknown";
        }
    }

    @Override
    public PageResult<OperationLogDTO> listMine(Long userId, int page, int size) {
        Page<SysOperationLog> p = new Page<>(Math.max(page, 1), Math.max(size, 1));
        LambdaQueryWrapper<SysOperationLog> q = new LambdaQueryWrapper<SysOperationLog>()
                .eq(SysOperationLog::getUserId, userId)
                .orderByDesc(SysOperationLog::getCreatedAt);
        Page<SysOperationLog> result = mapper.selectPage(p, q);
        List<OperationLogDTO> records = result.getRecords().stream().map(e -> {
            OperationLogDTO d = new OperationLogDTO();
            d.setId(e.getId());
            d.setModule(e.getModule());
            d.setOperation(e.getOperation());
            d.setSuccess(e.getSuccess() != null && e.getSuccess() == 1);
            d.setIp(e.getIp());
            d.setDetail(e.getDetail());
            d.setCreatedAt(e.getCreatedAt());
            return d;
        }).collect(Collectors.toList());
        return PageResult.of(records, result.getTotal(), p.getCurrent(), p.getSize());
    }
}
