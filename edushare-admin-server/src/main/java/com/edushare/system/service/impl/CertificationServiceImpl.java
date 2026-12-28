package com.edushare.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.notification.push.SystemNotificationPublisher;
import com.edushare.system.dto.CertAuditRequest;
import com.edushare.system.dto.CertStatusResponse;
import com.edushare.system.dto.SchoolCandidate;
import com.edushare.system.dto.SchoolVerifyAuditRequest;
import com.edushare.system.dto.SchoolVerifyRequestDTO;
import com.edushare.system.entity.EduSchool;
import com.edushare.system.entity.EduSchoolVerifyRequest;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.EduSchoolMapper;
import com.edushare.system.mapper.EduSchoolVerifyRequestMapper;
import com.edushare.system.mapper.SysUserMapper;
import com.edushare.system.service.CertificationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** B 端学校认证管理实现：与 C 端共用 edu_school / edu_school_verify_request 表。 */
@Service
public class CertificationServiceImpl implements CertificationService {

    private static final String ST_PENDING = "PENDING";
    private static final String ST_CERTIFIED = "CERTIFIED";
    private static final String ST_REJECTED = "REJECTED";
    private static final String ST_UNVERIFIED = "UNVERIFIED";

    private final SysUserMapper userMapper;
    private final EduSchoolMapper schoolMapper;
    private final EduSchoolVerifyRequestMapper verifyRequestMapper;
    private final SystemNotificationPublisher notificationPublisher;

    public CertificationServiceImpl(SysUserMapper userMapper,
                                    EduSchoolMapper schoolMapper,
                                    EduSchoolVerifyRequestMapper verifyRequestMapper,
                                    SystemNotificationPublisher notificationPublisher) {
        this.userMapper = userMapper;
        this.schoolMapper = schoolMapper;
        this.verifyRequestMapper = verifyRequestMapper;
        this.notificationPublisher = notificationPublisher;
    }

    private void requireAdmin(Long adminId) {
        SysUser admin = adminId == null ? null : userMapper.selectById(adminId);
        if (admin == null || !"ADMIN".equals(admin.getRole())) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅管理员可操作");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long adminId, CertAuditRequest request) {
        requireAdmin(adminId);
        if (request == null || request.getUserId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST);
        }
        String decision = request.getDecision() == null ? "" : request.getDecision().trim().toUpperCase();
        if (!"APPROVED".equals(decision) && !"REJECTED".equals(decision)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "审核结论必须是 APPROVED / REJECTED");
        }
        SysUser target = userMapper.selectById(request.getUserId());
        if (target == null) throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        if (!ST_PENDING.equals(target.getCertStatus())) {
            throw new BizException(ErrorCode.CERT_NOT_PENDING);
        }
        target.setCertStatus("APPROVED".equals(decision) ? ST_CERTIFIED : ST_REJECTED);
        // 审核通过时同步 sys_user.school_id = cert_school_id（edu_school.id），
        // 课程导入、校园圈、用户资料与管理端统计均使用同一学校 ID 口径
        if ("APPROVED".equals(decision) && target.getCertSchoolId() != null) {
            target.setSchoolId(target.getCertSchoolId());
        }
        target.setCertAuditedBy(adminId);
        target.setCertAuditedAt(LocalDateTime.now());
        target.setCertReason("REJECTED".equals(decision) ? request.getReason() : null);
        userMapper.updateById(target);
        // 同步关闭该用户对应的待审核认证申请，避免管理端另一审核页仍显示已处理请求。
        try {
            verifyRequestMapper.update(null, new LambdaUpdateWrapper<EduSchoolVerifyRequest>()
                    .eq(EduSchoolVerifyRequest::getUserId, request.getUserId())
                    .eq(EduSchoolVerifyRequest::getStatus, ST_PENDING)
                    .set(EduSchoolVerifyRequest::getStatus, "APPROVED".equals(decision) ? "APPROVED" : ST_REJECTED)
                    .set(EduSchoolVerifyRequest::getReason, "REJECTED".equals(decision) ? request.getReason() : null)
                    .set(EduSchoolVerifyRequest::getAuditedAt, LocalDateTime.now()));
        } catch (Exception ignored) {
            // 新学校核验申请可能不存在，不影响认证审核主流程
        }
        try {
            notificationPublisher.publish(target.getId(),
                    "APPROVED".equals(decision)
                            ? "学校认证成功，已解锁校园圈与公开知识库权限"
                            : "学校认证未通过：" + (request.getReason() == null || request.getReason().isBlank()
                                ? "请重新提交学信网学籍在线验证报告" : request.getReason()),
                    adminId, "管理员");
        } catch (Exception ignored) {
            // 通知失败不影响审核主流程
        }
    }

    @Override
    public List<CertStatusResponse> pendingList(Long adminId) {
        requireAdmin(adminId);
        List<SysUser> users = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getCertStatus, ST_PENDING)
                .eq(SysUser::getDeleted, 0)
                .orderByAsc(SysUser::getId));
        List<CertStatusResponse> result = new ArrayList<>();
        for (SysUser u : users) result.add(toStatus(u));
        return result;
    }

    @Override
    public List<java.util.Map<String, Object>> pendingDetails(Long adminId) {
        requireAdmin(adminId);
        List<SysUser> users = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getCertStatus, ST_PENDING)
                .eq(SysUser::getDeleted, 0)
                .orderByAsc(SysUser::getId));
        List<java.util.Map<String, Object>> out = new java.util.ArrayList<>();
        for (SysUser u : users) {
            java.util.Map<String, Object> item = new java.util.HashMap<>();
            item.put("userId", u.getId());
            item.put("username", u.getUsername());
            item.put("certRealName", u.getCertRealName());
            item.put("certReportImageUrl", u.getCertReportImageUrl());
            item.put("certSchoolId", u.getCertSchoolId());
            EduSchool school = u.getCertSchoolId() == null ? null : schoolMapper.selectById(u.getCertSchoolId());
            item.put("certSchoolName", school == null ? null : school.getSchoolName());
            item.put("createdAt", u.getUpdatedAt());
            out.add(item);
        }
        return out;
    }

    @Override
    public List<SchoolCandidate> schools() {
        List<EduSchool> schools = schoolMapper.selectList(new LambdaQueryWrapper<EduSchool>()
                .orderByAsc(EduSchool::getId));
        List<SchoolCandidate> result = new ArrayList<>();
        for (EduSchool s : schools) {
            result.add(new SchoolCandidate(s.getId(), s.getSchoolName(), s.getSchoolCode()));
        }
        return result;
    }

    @Override
    public List<SchoolVerifyRequestDTO> pendingSchoolVerifies(Long adminId) {
        requireAdmin(adminId);
        List<EduSchoolVerifyRequest> list = verifyRequestMapper.selectList(
                new LambdaQueryWrapper<EduSchoolVerifyRequest>()
                        .eq(EduSchoolVerifyRequest::getStatus, ST_PENDING)
                        .orderByAsc(EduSchoolVerifyRequest::getId));
        List<SchoolVerifyRequestDTO> result = new ArrayList<>();
        for (EduSchoolVerifyRequest r : list) {
            SchoolVerifyRequestDTO d = new SchoolVerifyRequestDTO();
            d.setId(r.getId());
            d.setSchoolName(r.getSchoolName());
            d.setUserId(r.getUserId());
            d.setStatus(r.getStatus());
            d.setReason(r.getReason());
            d.setCreatedAt(r.getCreatedAt());
            d.setAuditedAt(r.getAuditedAt());
            d.setSchoolId(r.getSchoolId());
            d.setRealName(r.getRealName());
            d.setReportImageUrl(r.getReportImageUrl());
            d.setSchoolNameRaw(r.getSchoolNameRaw());
            result.add(d);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void auditSchoolVerify(Long adminId, SchoolVerifyAuditRequest request) {
        requireAdmin(adminId);
        if (request == null || request.getRequestId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST);
        }
        String decision = request.getDecision() == null ? "" : request.getDecision().trim().toUpperCase();
        if (!"APPROVED".equals(decision) && !"REJECTED".equals(decision)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "审核结论必须是 APPROVED / REJECTED");
        }
        EduSchoolVerifyRequest req = verifyRequestMapper.selectById(request.getRequestId());
        if (req == null || !ST_PENDING.equals(req.getStatus())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该申请不存在或已处理");
        }
        if ("APPROVED".equals(decision)) {
            EduSchool school = schoolMapper.selectOne(new LambdaQueryWrapper<EduSchool>()
                    .eq(EduSchool::getSchoolName, req.getSchoolName()).last("LIMIT 1"));
            if (school == null) {
                school = new EduSchool();
                school.setSchoolName(req.getSchoolName());
                school.setCreatedAt(LocalDateTime.now());
                schoolMapper.insert(school);
            }
            req.setSchoolId(school.getId());
        }
        req.setStatus("APPROVED".equals(decision) ? "APPROVED" : ST_REJECTED);
        req.setReason("REJECTED".equals(decision) ? request.getReason() : null);
        req.setAuditedAt(LocalDateTime.now());
        verifyRequestMapper.updateById(req);
        // 同步 sys_user 的认证状态，避免管理端从「学校认证人工复核」页签通过后用户仍停留在审核中
        if (req.getUserId() != null) {
            SysUser target = userMapper.selectById(req.getUserId());
            if (target != null && ST_PENDING.equals(target.getCertStatus())) {
                boolean approved = "APPROVED".equals(decision);
                target.setCertStatus(approved ? ST_CERTIFIED : ST_REJECTED);
                if (approved && target.getCertSchoolId() == null && req.getSchoolId() != null) {
                    target.setCertSchoolId(req.getSchoolId());
                    target.setSchoolId(req.getSchoolId());
                }
                target.setCertAuditedBy(adminId);
                target.setCertAuditedAt(LocalDateTime.now());
                target.setCertReason(approved ? null : request.getReason());
                userMapper.updateById(target);
                try {
                    notificationPublisher.publish(target.getId(),
                            approved ? "学校认证成功，已解锁校园圈与公开知识库权限"
                                    : "学校认证未通过：" + (request.getReason() == null || request.getReason().isBlank()
                                        ? "请重新提交学信网学籍在线验证报告" : request.getReason()),
                            adminId, "管理员");
                } catch (Exception ignored) {
                    // 通知失败不影响审核主流程
                }
            }
        }
    }

    private CertStatusResponse toStatus(SysUser u) {
        CertStatusResponse r = new CertStatusResponse();
        r.setUserId(u.getId());
        r.setUsername(u.getUsername());
        r.setCertStatus(u.getCertStatus() == null ? ST_UNVERIFIED : u.getCertStatus());
        r.setCertRealName(u.getCertRealName());
        r.setCertSchoolId(u.getCertSchoolId());
        r.setCertReason(u.getCertReason());
        r.setCertReportImageUrl(u.getCertReportImageUrl());
        if (u.getCertSchoolId() != null) {
            EduSchool s = schoolMapper.selectById(u.getCertSchoolId());
            if (s != null) r.setCertSchoolName(s.getSchoolName());
        }
        return r;
    }
}
