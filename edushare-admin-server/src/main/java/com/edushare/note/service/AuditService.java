package com.edushare.note.service;

import com.edushare.note.dto.AuditRequest;
import com.edushare.note.entity.SysAuditRecord;

import java.util.List;

/** B 端笔记分享审核服务（人工审核 + 审核记录查询） */
public interface AuditService {
    void auditNote(Long operatorId, AuditRequest request);
    List<SysAuditRecord> listRecords(Long operatorId, Long noteId);
}
