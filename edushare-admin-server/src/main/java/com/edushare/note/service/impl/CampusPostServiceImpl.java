package com.edushare.note.service.impl;

import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.note.entity.CampusPost;
import com.edushare.note.mapper.CampusPostMapper;
import com.edushare.note.service.CampusPostService;
import com.edushare.note.service.ContentReviewQueueService;
import com.edushare.system.entity.SysOperationLog;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.SysOperationLogMapper;
import com.edushare.system.mapper.SysUserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** B 端校园帖审核实现：固化 SQL 状态并出队，写操作日志。 */
@Service
public class CampusPostServiceImpl implements CampusPostService {

    private final SysUserMapper userMapper;
    private final CampusPostMapper campusPostMapper;
    private final SysOperationLogMapper operationLogMapper;
    private final ContentReviewQueueService queueService;

    public CampusPostServiceImpl(SysUserMapper userMapper,
                                 CampusPostMapper campusPostMapper,
                                 SysOperationLogMapper operationLogMapper,
                                 ContentReviewQueueService queueService) {
        this.userMapper = userMapper;
        this.campusPostMapper = campusPostMapper;
        this.operationLogMapper = operationLogMapper;
        this.queueService = queueService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void auditPost(Long operatorId, Long postId, String decision) {
        SysUser operator = operatorId == null ? null : userMapper.selectById(operatorId);
        if (operator == null || !"ADMIN".equals(operator.getRole())) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅管理员可审核校园帖");
        }
        String d = decision == null ? "" : decision.trim().toUpperCase();
        if (!"APPROVED".equals(d) && !"REJECTED".equals(d)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "审核结论必须是 APPROVED / REJECTED");
        }
        CampusPost post = campusPostMapper.selectById(postId);
        if (post == null) throw new BizException(ErrorCode.NOT_FOUND, "帖子不存在");
        post.setAuditStatus(d);
        post.setUpdatedAt(LocalDateTime.now());
        campusPostMapper.updateById(post);
        queueService.remove("CAMPUS_POST", postId);

        SysOperationLog log = new SysOperationLog();
        log.setUserId(operatorId);
        log.setUsername(operator.getUsername());
        log.setModule("内容审核");
        log.setOperation("审核校园帖");
        log.setSuccess(1);
        log.setDetail("帖子ID=" + postId + "，结论=" + d);
        log.setCreatedAt(LocalDateTime.now());
        operationLogMapper.insert(log);
    }
}
