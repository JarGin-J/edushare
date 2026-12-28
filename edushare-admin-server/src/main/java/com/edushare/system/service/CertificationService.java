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
    /** 管理员：待审核学校认证明细（含姓名、学校、学信网截图） */
    List<java.util.Map<String, Object>> pendingDetails(Long adminId);
    List<SchoolCandidate> schools();
    List<SchoolVerifyRequestDTO> pendingSchoolVerifies(Long adminId);
    void auditSchoolVerify(Long adminId, SchoolVerifyAuditRequest request);
}
