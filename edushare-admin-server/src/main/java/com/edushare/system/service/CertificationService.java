package com.edushare.system.service;

import com.edushare.system.dto.CertAuditRequest;
import com.edushare.system.dto.CertStatusResponse;
import com.edushare.system.dto.SchoolCandidate;
import com.edushare.system.dto.SchoolVerifyAuditRequest;
import com.edushare.system.dto.SchoolVerifyRequestDTO;

import java.util.List;

/** B 端学校认证管理（仅管理员端点；用户端 OCR/提交功能不在此独立工程） */
public interface CertificationService {
    void audit(Long adminId, CertAuditRequest request);
    List<CertStatusResponse> pendingList(Long adminId);
    List<SchoolCandidate> schools();
    List<SchoolVerifyRequestDTO> pendingSchoolVerifies(Long adminId);
    void auditSchoolVerify(Long adminId, SchoolVerifyAuditRequest request);
}
