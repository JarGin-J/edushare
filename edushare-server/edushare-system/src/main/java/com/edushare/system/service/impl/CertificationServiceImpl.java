package com.edushare.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.ocr.dto.OcrRequest;
import com.edushare.ocr.dto.OcrResult;
import com.edushare.ocr.service.OcrService;
import com.edushare.storage.dto.StorageObjectResponse;
import com.edushare.storage.service.StorageService;
import com.edushare.system.dto.*;
import com.edushare.system.entity.EduSchool;
import com.edushare.system.entity.EduSchoolVerifyRequest;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.EduSchoolMapper;
import com.edushare.system.mapper.EduSchoolVerifyRequestMapper;
import com.edushare.system.mapper.SysUserMapper;
import com.edushare.system.service.ReportPageAiChecker;
import com.edushare.system.service.CertificationService;
import com.edushare.system.service.CertReportParser;
import com.edushare.system.service.SchoolVerificationService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * 学校认证实现：
 * 1) AI 判定上传图片是否为学信网《学籍在线验证报告》页面；
 * 2) OCR 提取姓名/学校 → 匹配 edu_school；
 * 3) 匹配不到时自动询问 AI 学校是否真实存在；REAL → 直接认证通过并发成功通知；
 * 4) UNKNOWN/FAKE → 推送人工审核（姓名/学校/学信网截图），向用户发「正在审核中」通知；
 * 5) 人工审核通过/驳回同样发通知。
 */
@Service
public class CertificationServiceImpl implements CertificationService {

    private static final String ST_UNVERIFIED = "UNVERIFIED";
    private static final String ST_PENDING = "PENDING";
    private static final String ST_CERTIFIED = "CERTIFIED";
    private static final String ST_REJECTED = "REJECTED";
    private static final String MATCH_UNIQUE = "UNIQUE";
    private static final String MATCH_CANDIDATES = "CANDIDATES";
    private static final String MATCH_NONE = "NONE";

    private final OcrService ocrService;
    private final SysUserMapper userMapper;
    private final EduSchoolMapper schoolMapper;
    private final EduSchoolVerifyRequestMapper verifyRequestMapper;
    private final CertReportParser parser;
    private final ReportPageAiChecker reportAiChecker;
    private final StorageService storageService;
    private final ApplicationEventPublisher eventPublisher;
    private final ObjectProvider<SchoolVerificationService> schoolVerificationProvider;

    public CertificationServiceImpl(OcrService ocrService,
                                    SysUserMapper userMapper,
                                    EduSchoolMapper schoolMapper,
                                    EduSchoolVerifyRequestMapper verifyRequestMapper,
                                    CertReportParser parser,
                                    ReportPageAiChecker reportAiChecker,
                                    StorageService storageService,
                                    ApplicationEventPublisher eventPublisher,
                                    ObjectProvider<SchoolVerificationService> schoolVerificationProvider) {
        this.ocrService = ocrService;
        this.userMapper = userMapper;
        this.schoolMapper = schoolMapper;
        this.verifyRequestMapper = verifyRequestMapper;
        this.parser = parser;
        this.reportAiChecker = reportAiChecker;
        this.storageService = storageService;
        this.eventPublisher = eventPublisher;
        this.schoolVerificationProvider = schoolVerificationProvider;
    }

    @Override
    public CertRecognizeResult recognize(Long userId, CertRecognizeRequest request) {
        if (userId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        if (request == null || request.getImageBase64() == null || request.getImageBase64().isBlank()) {
            throw new BizException(ErrorCode.OCR_IMAGE_INVALID);
        }
        OcrRequest ocrReq = new OcrRequest();
        ocrReq.setImageBase64(request.getImageBase64());
        ocrReq.setEngine("auto");
        ocrReq.setPreprocess(true);
        ocrReq.setPsm(6);
        OcrResult ocr = ocrService.recognize(userId, ocrReq);
        String text = ocr == null ? "" : ocr.getText();
        if (text == null || text.isBlank()) throw new BizException(ErrorCode.CERT_RECOGNIZE_FAILED);

        // AI 先判定是否为学信网在线验证报告页面
        if (!reportAiChecker.isOnlineReport(text)) {
            throw new BizException(ErrorCode.CERT_RECOGNIZE_FAILED,
                    "AI 识别该图片不是学信网学籍在线验证报告页面，请上传正确的报告截图");
        }
        CertReportParser.Fields fields = parser.parse(text);
        if (fields.realName == null || fields.realName.isEmpty()
                || fields.schoolName == null || fields.schoolName.isEmpty()) {
            throw new BizException(ErrorCode.CERT_RECOGNIZE_FAILED,
                    "未能从报告中识别到姓名或学校名称，请换一张更清晰的图片");
        }

        List<EduSchool> schools = schoolMapper.selectList(new LambdaQueryWrapper<EduSchool>()
                .orderByAsc(EduSchool::getId));
        List<SchoolCandidate> matched = new ArrayList<>();
        String schoolKey = normalize(fields.schoolName);
        for (EduSchool s : schools) {
            if (s.getSchoolName() == null) continue;
            String sk = normalize(s.getSchoolName());
            if (sk.contains(schoolKey) || schoolKey.contains(sk)) {
                matched.add(new SchoolCandidate(s.getId(), s.getSchoolName(), s.getSchoolCode()));
            }
        }
        CertRecognizeResult result = new CertRecognizeResult();
        result.setRealName(fields.realName);
        result.setSchoolNameRaw(fields.schoolName);
        result.setOcrText(text);
        result.setReportPageCheck("YES");
        if (matched.size() == 1) {
            result.setMatchStatus(MATCH_UNIQUE);
            result.setMatchedSchoolId(matched.get(0).getId());
            result.setMatchedSchoolName(matched.get(0).getSchoolName());
        } else if (matched.size() > 1) {
            result.setMatchStatus(MATCH_CANDIDATES);
            result.setCandidates(matched);
        } else {
            result.setMatchStatus(MATCH_NONE);
            result.setCandidates(new ArrayList<>());
            verifyNewSchoolWithAi(userId, fields.schoolName, result);
        }
        return result;
    }

    /** 系统内匹配不到时自动向 AI 查询学校真实性。 */
    private void verifyNewSchoolWithAi(Long userId, String schoolName, CertRecognizeResult result) {
        SchoolVerificationService verifier = schoolVerificationProvider.getIfAvailable();
        String verdict = (verifier == null || !verifier.available()) ? "UNKNOWN" : verifier.verify(schoolName);
        result.setAiVerification(verdict);
        if ("REAL".equals(verdict)) {
            EduSchool existing = schoolMapper.selectOne(new LambdaQueryWrapper<EduSchool>()
                    .eq(EduSchool::getSchoolName, schoolName).last("LIMIT 1"));
            if (existing == null) {
                EduSchool school = new EduSchool();
                school.setSchoolName(schoolName);
                school.setCreatedAt(LocalDateTime.now());
                schoolMapper.insert(school);
                existing = school;
            }
            result.setNewSchoolId(existing.getId());
            result.setNewSchoolName(existing.getSchoolName());
            result.setNeedManualReview(false);
            result.setMatchStatus(MATCH_UNIQUE);
            result.setMatchedSchoolId(existing.getId());
            result.setMatchedSchoolName(existing.getSchoolName());
        } else {
            result.setNeedManualReview(true);
            EduSchoolVerifyRequest req = new EduSchoolVerifyRequest();
            req.setSchoolName(schoolName);
            req.setUserId(userId);
            req.setStatus("PENDING");
            req.setCreatedAt(LocalDateTime.now());
            verifyRequestMapper.insert(req);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submit(Long userId, CertSubmitRequest request) {
        if (userId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        if (request == null || request.getSchoolId() == null
                || request.getRealName() == null || request.getRealName().isBlank()
                || request.getImageBase64() == null || request.getImageBase64().isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "姓名、学校和学信网截图不能为空");
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null) throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        String st = user.getCertStatus() == null ? ST_UNVERIFIED : user.getCertStatus();
        if (!ST_UNVERIFIED.equals(st) && !ST_REJECTED.equals(st)) {
            throw new BizException(ErrorCode.CERT_NOT_PENDING, "当前状态不可提交认证");
        }
        EduSchool school = schoolMapper.selectById(request.getSchoolId());
        if (school == null) throw new BizException(ErrorCode.CERT_SCHOOL_NOT_FOUND);

        String imageUrl = uploadReportImage(userId, request.getImageBase64());
        user.setCertRealName(request.getRealName().trim());
        user.setCertSchoolId(request.getSchoolId());
        user.setCertReportImageUrl(imageUrl);
        user.setCertReason(null);

        // AI 已确认的新学校（刚创建）：直接认证通过并发成功通知
        if (Boolean.TRUE.equals(request.getAiConfirmedNewSchool())
                && school.getCreatedAt() != null
                && java.time.Duration.between(school.getCreatedAt(), LocalDateTime.now()).toMinutes() < 60) {
            user.setCertStatus(ST_CERTIFIED);
            // 学校认证通过后同步 sys_user.school_id 与 cert_school_id（均为 edu_school.id），
            // 避免课程导入/用户资料/管理端统计读 school_id 时为空
            user.setSchoolId(request.getSchoolId());
            user.setCertAuditedBy(null);
            user.setCertAuditedAt(LocalDateTime.now());
            userMapper.updateById(user);
            eventPublisher.publishEvent(new CertificationResultEvent(userId, ST_CERTIFIED, null));
            return;
        }

        // 其余情况：人工审核 + 「正在审核中」通知
        user.setCertStatus(ST_PENDING);
        userMapper.updateById(user);
        // 用户重新提交认证时，关闭此前未处理的新学校人工核验申请，避免管理端审核旧请求；
        // 使用 LambdaUpdateWrapper 显式 set，避免空实体生成非法的 UPDATE ... WHERE 语句。
        verifyRequestMapper.update(null, new LambdaUpdateWrapper<EduSchoolVerifyRequest>()
                .eq(EduSchoolVerifyRequest::getUserId, userId)
                .eq(EduSchoolVerifyRequest::getStatus, ST_PENDING)
                .set(EduSchoolVerifyRequest::getStatus, ST_REJECTED)
                .set(EduSchoolVerifyRequest::getReason, "用户已重新提交认证")
                .set(EduSchoolVerifyRequest::getAuditedAt, LocalDateTime.now()));
        // 同步落一条待人工审核的认证申请，使管理端「学校认证人工复核」与「用户学校认证审核」
        // 两个入口看到同一条最新提交（含姓名、学校与学信网截图），避免只写 sys_user 导致审核列表缺失。
        EduSchoolVerifyRequest pending = new EduSchoolVerifyRequest();
        pending.setSchoolName(school.getSchoolName());
        pending.setSchoolNameRaw(school.getSchoolName());
        pending.setUserId(userId);
        pending.setRealName(user.getCertRealName());
        pending.setReportImageUrl(imageUrl);
        pending.setStatus(ST_PENDING);
        pending.setCreatedAt(LocalDateTime.now());
        verifyRequestMapper.insert(pending);
        eventPublisher.publishEvent(new CertificationResultEvent(userId, ST_PENDING, null));
    }

    private String uploadReportImage(Long userId, String imageBase64) {
        try {
            String b64 = imageBase64.contains(",") ? imageBase64.substring(imageBase64.indexOf(',') + 1) : imageBase64;
            byte[] bytes = Base64.getDecoder().decode(b64);
            MultipartFile multipart = new InMemoryMultipartFile("cert_report.jpg", "image/jpeg", bytes);
            StorageObjectResponse resp = storageService.upload(userId, multipart, "cert_report");
            return resp == null ? null : resp.getUrl();
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public CertStatusResponse status(Long userId) {
        if (userId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        SysUser user = userMapper.selectById(userId);
        if (user == null) throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        return toStatus(user);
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

    private static class InMemoryMultipartFile implements MultipartFile {
        private final String name;
        private final String contentType;
        private final byte[] bytes;
        InMemoryMultipartFile(String name, String contentType, byte[] bytes) {
            this.name = name; this.contentType = contentType; this.bytes = bytes;
        }
        public String getName() { return "file"; }
        public String getOriginalFilename() { return name; }
        public String getContentType() { return contentType; }
        public boolean isEmpty() { return bytes == null || bytes.length == 0; }
        public long getSize() { return bytes == null ? 0 : bytes.length; }
        public byte[] getBytes() { return bytes; }
        public java.io.InputStream getInputStream() { return new java.io.ByteArrayInputStream(bytes); }
        public void transferTo(java.io.File dest) throws java.io.IOException { java.nio.file.Files.write(dest.toPath(), bytes); }
    }

    private static String normalize(String s) {
        if (s == null) return "";
        return s.replaceAll("[\\s()（）·.,，。]", "").toLowerCase();
    }
}
