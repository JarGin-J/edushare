package com.edushare.note.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.note.dto.AuditRequest;
import com.edushare.note.entity.EduNote;
import com.edushare.note.entity.SysAuditRecord;
import com.edushare.note.mapper.EduNoteMapper;
import com.edushare.note.mapper.SysAuditRecordMapper;
import com.edushare.note.service.AuditService;
import com.edushare.note.service.ContentReviewQueueService;
import com.edushare.system.entity.SysOperationLog;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.SysOperationLogMapper;
import com.edushare.system.mapper.SysUserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/** B 端笔记审核实现：PENDING 流转到 APPROVED/REJECTED，写审计记录。新工程无知识库，省略入库事件。 */
@Service
public class AuditServiceImpl implements AuditService {

    private static final Set<String> ALLOWED_SOURCES = Set.of("MANUAL", "SYSTEM", "AI");
    private static final String ROLE_ADMIN = "ADMIN";
    private static final String AUDIT_PENDING = "PENDING";
    private static final String AUDIT_APPROVED = "APPROVED";
    private static final String AUDIT_REJECTED = "REJECTED";
    private static final String BIZ_TYPE_NOTE_SHARE = "NOTE_SHARE";

    private final EduNoteMapper noteMapper;
    private final SysAuditRecordMapper auditRecordMapper;
    private final SysUserMapper userMapper;
    private final ContentReviewQueueService reviewQueueService;
    private final SysOperationLogMapper operationLogMapper;

    public AuditServiceImpl(EduNoteMapper noteMapper,
                            SysAuditRecordMapper auditRecordMapper,
                            SysUserMapper userMapper,
                            ContentReviewQueueService reviewQueueService,
                            SysOperationLogMapper operationLogMapper) {
        this.noteMapper = noteMapper;
        this.auditRecordMapper = auditRecordMapper;
        this.userMapper = userMapper;
        this.reviewQueueService = reviewQueueService;
        this.operationLogMapper = operationLogMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void auditNote(Long operatorId, AuditRequest request) {
        String source = request.getSource() == null ? "" : request.getSource().trim().toUpperCase();
        String decision = request.getDecision() == null ? "" : request.getDecision().trim().toUpperCase();

        if (!ALLOWED_SOURCES.contains(source)) {
            throw new BizException(ErrorCode.AUDIT_SOURCE_INVALID);
        }
        if (!AUDIT_APPROVED.equals(decision) && !AUDIT_REJECTED.equals(decision)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "审核结论必须是 APPROVED / REJECTED");
        }
        if ("MANUAL".equals(source)) {
            if (operatorId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
            SysUser operator = userMapper.selectById(operatorId);
            if (operator == null || !ROLE_ADMIN.equals(operator.getRole())) {
                throw new BizException(ErrorCode.FORBIDDEN, "仅管理员可人工审核");
            }
        } else if (operatorId != null) {
            throw new BizException(ErrorCode.FORBIDDEN, "SYSTEM / AI 审核仅供内部调用");
        }

        EduNote note = noteMapper.selectById(request.getNoteId());
        if (note == null) throw new BizException(ErrorCode.NOTE_NOT_FOUND);
        if (!AUDIT_PENDING.equals(note.getAuditStatus())) {
            throw new BizException(ErrorCode.AUDIT_NOT_PENDING);
        }

        EduNote update = new EduNote();
        update.setId(note.getId());
        update.setAuditStatus(decision);
        noteMapper.updateById(update);
        // 审核与出队同事务：避免状态已改但残留队列导致重复审核
        reviewQueueService.remove(BIZ_TYPE_NOTE_SHARE, note.getId());

        SysAuditRecord record = new SysAuditRecord();
        record.setBizType(BIZ_TYPE_NOTE_SHARE);
        record.setBizId(note.getId());
        record.setOperatorId(operatorId);
        record.setSource(source);
        record.setAction(decision);
        record.setDetail(request.getReason());
        auditRecordMapper.insert(record);

        SysUser operator = operatorId == null ? null : userMapper.selectById(operatorId);
        SysOperationLog log = new SysOperationLog();
        log.setUserId(operatorId);
        log.setUsername(operator == null ? null : operator.getUsername());
        log.setModule("内容审核");
        log.setOperation("审核笔记");
        log.setSuccess(1);
        log.setDetail("笔记ID=" + note.getId() + "，结论=" + decision);
        log.setCreatedAt(java.time.LocalDateTime.now());
        operationLogMapper.insert(log);
    }

    @Override
    public List<SysAuditRecord> listRecords(Long operatorId, Long noteId) {
        if (noteId == null) throw new BizException(ErrorCode.BAD_REQUEST, "noteId 不能为空");
        if (operatorId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        SysUser operator = userMapper.selectById(operatorId);
        if (operator == null || !ROLE_ADMIN.equals(operator.getRole())) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅管理员可查询审核记录");
        }
        return auditRecordMapper.selectList(new LambdaQueryWrapper<SysAuditRecord>()
                .eq(SysAuditRecord::getBizType, BIZ_TYPE_NOTE_SHARE)
                .eq(SysAuditRecord::getBizId, noteId)
                .orderByDesc(SysAuditRecord::getCreatedAt));
    }
}
