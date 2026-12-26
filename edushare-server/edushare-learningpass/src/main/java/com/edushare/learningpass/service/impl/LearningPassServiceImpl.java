package com.edushare.learningpass.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.course.entity.EduCourse;
import com.edushare.course.entity.EduCourseMember;
import com.edushare.course.entity.EduCourseOffering;
import com.edushare.course.mapper.EduCourseMapper;
import com.edushare.course.mapper.EduCourseMemberMapper;
import com.edushare.course.mapper.EduCourseOfferingMapper;
import com.edushare.course.service.CourseService;
import com.edushare.learningpass.dto.CourseImportRequest;
import com.edushare.learningpass.dto.CourseMatchDTO;
import com.edushare.learningpass.dto.ImportedCourseDTO;
import com.edushare.learningpass.dto.ImportResultDTO;
import com.edushare.learningpass.entity.SysSyncTask;
import com.edushare.learningpass.mapper.SysSyncTaskMapper;
import com.edushare.learningpass.service.LearningPassService;
import com.edushare.system.entity.EduSchool;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.EduSchoolMapper;
import com.edushare.system.mapper.SysUserMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 学习通课程导入实现（T03）。
 *
 * 课程匹配严格遵循设计文档 4.1：学校 → 学期 → 课程编号 → 教学班编号 → 课程名 → 教师，
 * 禁止仅按课程名合并不同学校/学期/教学班；歧义返回候选交由用户确认（FR-011）。
 */
@Service
public class LearningPassServiceImpl implements LearningPassService {

    private static final Integer STATUS_ACTIVE = 1;
    private static final String MATCH_UNIQUE = "UNIQUE";
    private static final String MATCH_AMBIGUOUS = "AMBIGUOUS";
    private static final String MATCH_NONE = "NONE";
    private static final String MATCH_ARCHIVED = "ARCHIVED";
    private static final String CERT_STATUS_CERTIFIED = "CERTIFIED";

    private final SysSyncTaskMapper syncTaskMapper;
    private final EduCourseOfferingMapper offeringMapper;
    private final EduCourseMapper courseMapper;
    private final EduCourseMemberMapper memberMapper;
    private final EduSchoolMapper schoolMapper;
    private final SysUserMapper userMapper;
    private final CourseService courseService;
    private final ObjectMapper objectMapper;

    public LearningPassServiceImpl(SysSyncTaskMapper syncTaskMapper,
                                   EduCourseOfferingMapper offeringMapper,
                                   EduCourseMapper courseMapper,
                                   EduCourseMemberMapper memberMapper,
                                   EduSchoolMapper schoolMapper,
                                   SysUserMapper userMapper,
                                   CourseService courseService,
                                   ObjectMapper objectMapper) {
        this.syncTaskMapper = syncTaskMapper;
        this.offeringMapper = offeringMapper;
        this.courseMapper = courseMapper;
        this.memberMapper = memberMapper;
        this.schoolMapper = schoolMapper;
        this.userMapper = userMapper;
        this.courseService = courseService;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ImportResultDTO importCourses(Long userId, CourseImportRequest request) {
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "请先登录");
        }
        // 需求10：仅已认证用户可导入课程；课程一律绑定到认证学校（certSchoolId），忽略请求中的学校名
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "当前用户不存在");
        }
        if (!CERT_STATUS_CERTIFIED.equals(user.getCertStatus())) {
            throw new BizException(ErrorCode.FORBIDDEN, "请先完成学校认证后再导入课程");
        }
        // 课程/开课实例的 school_id 与 edu_school.id、sys_user.cert_school_id 同口径；
        // 兼容历史数据：cert_school_id 为空时回退 school_id。
        Long certSchoolId = user.getCertSchoolId() != null ? user.getCertSchoolId() : user.getSchoolId();
        if (certSchoolId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "认证学校信息缺失，无法导入课程");
        }
        if (request == null || request.getCourses() == null || request.getCourses().isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "课程列表不能为空");
        }

        ImportResultDTO result = new ImportResultDTO();
        List<CourseMatchDTO> added = new ArrayList<>();
        List<CourseMatchDTO> existing = new ArrayList<>();
        List<CourseMatchDTO> updated = new ArrayList<>();
        List<CourseMatchDTO> unmatched = new ArrayList<>();
        List<CourseMatchDTO> archived = new ArrayList<>();

        int success = 0;
        int fail = 0;

        for (ImportedCourseDTO raw : request.getCourses()) {
            // 教师名按顿号拆分：每位老师单独建一门课（独立开课实例），课程名复用同一门
            for (ImportedCourseDTO imported : expandByTeachers(raw)) {
                // 需求10：匹配口径强制收敛到认证学校，避免匹配/加入到外校课程
                List<CourseMatchDTO> matches = matchOne(imported, certSchoolId);

                // 唯一匹配：建立/恢复成员关系
                if (matches.size() == 1 && MATCH_UNIQUE.equals(matches.get(0).getMatchType())) {
                    CourseMatchDTO match = matches.get(0);
                    EduCourseMember member = memberMapper.selectOne(new LambdaQueryWrapper<EduCourseMember>()
                            .eq(EduCourseMember::getOfferingId, match.getOfferingId())
                            .eq(EduCourseMember::getUserId, userId)
                            .last("LIMIT 1"));

                    if (member != null && STATUS_ACTIVE.equals(member.getStatus())) {
                        existing.add(match);
                    } else {
                        String source = hasText(request.getSource()) ? request.getSource() : "LEARNING_PASS";
                        if (member != null) {
                            // 曾退出 → 恢复成员关系（归档课程知识内容不受影响）
                            member.setStatus(STATUS_ACTIVE);
                            member.setJoinSource(source);
                            member.setJoinedAt(LocalDateTime.now());
                            memberMapper.updateById(member);
                            updated.add(match);
                        } else {
                            EduCourseMember fresh = new EduCourseMember();
                            fresh.setOfferingId(match.getOfferingId());
                            fresh.setUserId(userId);
                            fresh.setJoinSource(source);
                            fresh.setJoinedAt(LocalDateTime.now());
                            fresh.setStatus(STATUS_ACTIVE);
                            memberMapper.insert(fresh);
                            added.add(match);
                        }
                    }
                    success++;
                } else if (matches.size() == 1 && MATCH_ARCHIVED.equals(matches.get(0).getMatchType())) {
                    archived.add(matches.get(0));
                    fail++;
                } else {
                    // 用户 2026-12-06 决策：无法匹配的课程按学习通 courseId/clazzId 自动建开课实例并加入。
                    // 若存在多个 AMBIGUOUS 候选仍不自动选（避免选错教学班），返回用户确认。
                    if (matches.size() == 1 && MATCH_NONE.equals(matches.get(0).getMatchType())) {
                        CourseMatchDTO created = createOfferingAndJoin(imported, userId, certSchoolId);
                        if (created != null) {
                            added.add(created);
                            success++;
                            continue;
                        }
                    }
                    unmatched.addAll(matches);
                    fail++;
                }
            }
        }

        result.setAdded(added);
        result.setExisting(existing);
        result.setUpdated(updated);
        result.setUnmatched(unmatched);
        result.setArchived(archived);

        // 记录一次同步任务，便于客户端查询进度与结果
        SysSyncTask task = new SysSyncTask();
        task.setUserId(userId);
        task.setSource(hasText(request.getSource()) ? request.getSource() : "LEARNING_PASS");
        task.setStatus(fail == 0 ? "SUCCESS" : (success > 0 ? "PARTIAL" : "FAILED"));
        task.setTotalCount(request.getCourses().size());
        task.setSuccessCount(success);
        task.setFailCount(fail);
        task.setCreatedAt(LocalDateTime.now());
        try {
            task.setResultJson(objectMapper.writeValueAsString(result));
        } catch (Exception e) {
            task.setResultJson("{\"error\":\"serialize result failed\"}");
        }
        syncTaskMapper.insert(task);
        result.setTaskId(task.getId());

        return result;
    }

    /**
     * 无法匹配时按学习通 courseId/clazzId 自动建课程主体 + 开课实例，并加入当前用户。
     * 全程事务内执行（importCourses 带 @Transactional），失败返回 null 由调用方归入 unmatched。
     */
    private CourseMatchDTO createOfferingAndJoin(ImportedCourseDTO imported, Long userId, Long certSchoolId) {
        String courseCode = hasText(imported.getCourseCode()) ? imported.getCourseCode().trim() : null;
        String classCode = hasText(imported.getClassCode()) ? imported.getClassCode().trim() : null;
        String courseName = hasText(imported.getCourseName()) ? imported.getCourseName().trim() : null;
        if (courseCode == null && courseName == null) {
            return null;
        }

        // 需求10：学校强制取当前认证用户的 certSchoolId，忽略请求中的 schoolName。
        // schoolName 仅作为展示信息保留（不做归属判定），因此此处学校 ID 直接为认证学校 ID。
        Long schoolId = certSchoolId;

        // 1. 课程主体：多维身份（学校 + 来源平台 + 来源课程ID），避免不同学校的同号课程被错误合并。
        // 优先新口径精确匹配；向下兼容存量（旧数据 school_id=NULL、source_platform=MANUAL）。
        String sourcePlatform = "LEARNING_PASS";
        EduCourse course = null;
        if (courseCode != null) {
            // 新口径：来源平台 + 来源课程ID + 学校作用域
            LambdaQueryWrapper<EduCourse> identityQuery = new LambdaQueryWrapper<EduCourse>()
                    .eq(EduCourse::getSourcePlatform, sourcePlatform)
                    .eq(EduCourse::getSourceCourseCode, courseCode);
            if (schoolId != null) {
                identityQuery.eq(EduCourse::getSchoolId, schoolId);
            } else {
                identityQuery.isNull(EduCourse::getSchoolId);
            }
            course = courseMapper.selectOne(identityQuery.last("LIMIT 1"));

            // 兼容旧数据：学校作用域 + courseCode（旧导入未写 source_platform/source_course_code）
            if (course == null) {
                LambdaQueryWrapper<EduCourse> legacyQuery = new LambdaQueryWrapper<EduCourse>()
                        .eq(EduCourse::getCourseCode, courseCode);
                if (schoolId != null) {
                    legacyQuery.eq(EduCourse::getSchoolId, schoolId);
                } else {
                    legacyQuery.isNull(EduCourse::getSchoolId);
                }
                course = courseMapper.selectOne(legacyQuery.last("LIMIT 1"));
            }
        }
        if (course == null && courseName != null) {
            // 课程名兜底同样带学校作用域，避免不同学校同名课程被合并
            LambdaQueryWrapper<EduCourse> nameQuery = new LambdaQueryWrapper<EduCourse>()
                    .eq(EduCourse::getCourseName, courseName);
            if (schoolId != null) {
                nameQuery.eq(EduCourse::getSchoolId, schoolId);
            } else {
                nameQuery.isNull(EduCourse::getSchoolId);
            }
            course = courseMapper.selectOne(nameQuery.last("LIMIT 1"));
        }
        if (course == null) {
            course = new EduCourse();
            course.setCourseName(courseName != null ? courseName : courseCode);
            course.setCourseCode(courseCode);
            course.setSchoolId(schoolId);
            course.setSourcePlatform(sourcePlatform);
            course.setSourceCourseCode(courseCode);
            course.setDescription("学习通导入自动创建");
            course.setCreatedAt(LocalDateTime.now());
            courseMapper.insert(course);
        }

        // 2. 开课实例：按 course_id + school_id + semester + class_code + teacher 判断是否已建。
        // 学期参与区分——不同学期的同一门课各自独立开课实例；
        // 教师名参与区分——同一门课（同一 courseId/courseName）的每位老师各自独立开课实例。
        // 学校参与区分——不同学校的同名同学期课程不合并（与 matchOne 口径一致）。
        LambdaQueryWrapper<EduCourseOffering> offeringQuery = new LambdaQueryWrapper<EduCourseOffering>()
                .eq(EduCourseOffering::getCourseId, course.getId())
                .eq(schoolId != null, EduCourseOffering::getSchoolId, schoolId)
                .eq(hasText(imported.getSemester()), EduCourseOffering::getSemester,
                        imported.getSemester())
                .eq(classCode != null, EduCourseOffering::getClassCode, classCode)
                .eq(hasText(imported.getTeacherName()), EduCourseOffering::getTeacherName,
                        imported.getTeacherName() == null ? null : imported.getTeacherName().trim())
                .last("LIMIT 1");
        EduCourseOffering offering = offeringMapper.selectOne(offeringQuery);
        if (offering == null) {
            offering = new EduCourseOffering();
            offering.setCourseId(course.getId());
            // 学校：按 schoolName 精确解析到的 ID；无可靠学校信息时为 null（不猜测、不取库中第一条）
            offering.setSchoolId(schoolId);
            offering.setSemester(imported.getSemester());
            offering.setTeacherName(imported.getTeacherName());
            offering.setClassCode(classCode);
            offering.setSourceCourseCode(courseCode);
            offering.setSource("LEARNING_PASS");
            offering.setStatus(STATUS_ACTIVE);
            offering.setCreatedAt(LocalDateTime.now());
            offeringMapper.insert(offering);
        }

        // 3. 成员关系：已加入则复用
        EduCourseMember member = memberMapper.selectOne(new LambdaQueryWrapper<EduCourseMember>()
                .eq(EduCourseMember::getOfferingId, offering.getId())
                .eq(EduCourseMember::getUserId, userId)
                .last("LIMIT 1"));
        if (member != null && STATUS_ACTIVE.equals(member.getStatus())) {
            CourseMatchDTO match = new CourseMatchDTO();
            match.setOfferingId(offering.getId());
            match.setCourseName(course.getCourseName());
            match.setTeacherName(offering.getTeacherName());
            match.setSemester(offering.getSemester());
            match.setClassCode(offering.getClassCode());
            match.setMatchType(MATCH_UNIQUE);
            return match;
        }
        if (member != null) {
            member.setStatus(STATUS_ACTIVE);
            member.setJoinSource("LEARNING_PASS");
            member.setJoinedAt(LocalDateTime.now());
            memberMapper.updateById(member);
        } else {
            EduCourseMember fresh = new EduCourseMember();
            fresh.setOfferingId(offering.getId());
            fresh.setUserId(userId);
            fresh.setJoinSource("LEARNING_PASS");
            fresh.setJoinedAt(LocalDateTime.now());
            fresh.setStatus(STATUS_ACTIVE);
            memberMapper.insert(fresh);
        }

        CourseMatchDTO match = new CourseMatchDTO();
        match.setOfferingId(offering.getId());
        match.setCourseName(course.getCourseName());
        match.setTeacherName(offering.getTeacherName());
        match.setSemester(offering.getSemester());
        match.setClassCode(offering.getClassCode());
        match.setMatchType(MATCH_UNIQUE);
        return match;
    }

    @Override
    public List<CourseMatchDTO> matchCourses(CourseImportRequest request) {
        if (request == null || request.getCourses() == null) {
            return List.of();
        }
        List<CourseMatchDTO> all = new ArrayList<>();
        for (ImportedCourseDTO imported : request.getCourses()) {
            // 预览接口无认证上下文，保持按请求 schoolName 的原有匹配口径（传 null）
            all.addAll(matchOne(imported, null));
        }
        return all;
    }

    /**
     * 单门课程的多维度匹配。
     * 维度优先级：学校 → 学期 → 课程编号 → 教学班编号 → 课程名 → 教师；
     * 同名不同学校/学期/教学班视为不同开课实例。
     */
    private List<CourseMatchDTO> matchOne(ImportedCourseDTO imported, Long certSchoolId) {
        boolean hasSchool = hasText(imported.getSchoolName());
        boolean hasSemester = hasText(imported.getSemester());
        boolean hasCourseCode = hasText(imported.getCourseCode());
        boolean hasCourseName = hasText(imported.getCourseName());
        boolean hasClassCode = hasText(imported.getClassCode());
        boolean hasTeacher = hasText(imported.getTeacherName());

        // 所有维度均为空：无法匹配，不做全表扫描
        if (!hasSchool && !hasSemester && !hasCourseCode && !hasCourseName && !hasClassCode && !hasTeacher) {
            return List.of(toNoneMatch(imported));
        }

        // 需求10：导入路径强制按认证学校匹配（certSchoolId 非空），忽略请求中的 schoolName，
        // 避免把课程匹配到外校开课实例；预览路径（certSchoolId 为 null）保留原 schoolName 解析口径。
        Long schoolId = null;
        if (certSchoolId != null) {
            schoolId = certSchoolId;
        } else if (hasSchool) {
            EduSchool school = schoolMapper.selectOne(new LambdaQueryWrapper<EduSchool>()
                    .eq(EduSchool::getSchoolName, imported.getSchoolName().trim())
                    .last("LIMIT 1"));
            if (school == null) {
                return List.of(toNoneMatch(imported));
            }
            schoolId = school.getId();
        }

        // 课程主体：课程编号优先，课程名辅助；两者都填则同时满足（更严格）
        List<EduCourse> courses = null;
        LambdaQueryWrapper<EduCourse> courseQuery = new LambdaQueryWrapper<>();
        if (hasCourseCode) {
            courseQuery.eq(EduCourse::getCourseCode, imported.getCourseCode().trim());
        }
        if (hasCourseName) {
            courseQuery.eq(EduCourse::getCourseName, imported.getCourseName().trim());
        }
        courses = courseMapper.selectList(courseQuery);
        if ((hasCourseCode || hasCourseName) && courses.isEmpty()) {
            return List.of(toNoneMatch(imported));
        }

        // 开课实例：逐维度收紧，全部为 AND 关系
        LambdaQueryWrapper<EduCourseOffering> query = new LambdaQueryWrapper<>();
        if (schoolId != null) {
            query.eq(EduCourseOffering::getSchoolId, schoolId);
        }
        if (hasSemester) {
            query.eq(EduCourseOffering::getSemester, imported.getSemester().trim());
        }
        if (courses != null && !courses.isEmpty()) {
            query.in(EduCourseOffering::getCourseId,
                    courses.stream().map(EduCourse::getId).collect(Collectors.toList()));
        }
        if (hasClassCode) {
            query.eq(EduCourseOffering::getClassCode, imported.getClassCode().trim());
        }
        if (hasTeacher) {
            query.eq(EduCourseOffering::getTeacherName, imported.getTeacherName().trim());
        }
        query.orderByAsc(EduCourseOffering::getId);

        List<EduCourseOffering> offerings = offeringMapper.selectList(query);
        if (offerings.isEmpty()) {
            return List.of(toNoneMatch(imported));
        }

        // 缓存名称，避免 N+1 查询
        Map<Long, String> courseNames = new HashMap<>();
        Map<Long, String> schoolNames = new HashMap<>();
        for (EduCourse c : courseMapper.selectList(null)) {
            courseNames.put(c.getId(), c.getCourseName());
        }
        for (EduSchool s : schoolMapper.selectList(null)) {
            schoolNames.put(s.getId(), s.getSchoolName());
        }

        List<EduCourseOffering> active = offerings.stream()
                .filter(o -> STATUS_ACTIVE.equals(o.getStatus()))
                .collect(Collectors.toList());
        boolean hasArchived = offerings.size() > active.size();

        List<CourseMatchDTO> matches = new ArrayList<>();
        if (active.isEmpty()) {
            // 全部已归档 → ARCHIVED，不自动加入（FR-012 区分已归档课程）
            for (EduCourseOffering o : offerings) {
                matches.add(toMatch(o, MATCH_ARCHIVED, courseNames, schoolNames));
            }
        } else if (active.size() == 1) {
            matches.add(toMatch(active.get(0), MATCH_UNIQUE, courseNames, schoolNames));
        } else {
            // 多个候选 → AMBIGUOUS，展示给用户确认
            for (EduCourseOffering o : active) {
                matches.add(toMatch(o, MATCH_AMBIGUOUS, courseNames, schoolNames));
            }
        }
        // 归档候选也一并返回，供用户识别"已归档课程"
        if (!active.isEmpty() && hasArchived) {
            for (EduCourseOffering o : offerings) {
                if (!STATUS_ACTIVE.equals(o.getStatus())) {
                    matches.add(toMatch(o, MATCH_ARCHIVED, courseNames, schoolNames));
                }
            }
        }
        return matches;
    }

    private CourseMatchDTO toMatch(EduCourseOffering o, String matchType,
                                   Map<Long, String> courseNames, Map<Long, String> schoolNames) {
        CourseMatchDTO dto = new CourseMatchDTO();
        dto.setOfferingId(o.getId());
        dto.setCourseName(courseNames.get(o.getCourseId()));
        dto.setTeacherName(o.getTeacherName());
        dto.setSchoolName(schoolNames.get(o.getSchoolId()));
        dto.setSemester(o.getSemester());
        dto.setClassCode(o.getClassCode());
        dto.setMatchType(matchType);
        return dto;
    }

    private CourseMatchDTO toNoneMatch(ImportedCourseDTO imported) {
        CourseMatchDTO dto = new CourseMatchDTO();
        dto.setCourseName(imported.getCourseName());
        dto.setTeacherName(imported.getTeacherName());
        dto.setSchoolName(imported.getSchoolName());
        dto.setSemester(imported.getSemester());
        dto.setClassCode(imported.getClassCode());
        dto.setMatchType(MATCH_NONE);
        return dto;
    }

    @Override
    public void confirmAndJoin(Long userId, Long offeringId) {
        if (userId == null || offeringId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "参数不完整");
        }
        // 复用课程模块的加入逻辑（含课程存在校验、幂等、已退出恢复）
        courseService.joinCourse(userId, offeringId, "LEARNING_PASS");
    }

    @Override
    public SysSyncTask getTask(Long userId, Long taskId) {
        if (taskId == null || userId == null) {
            return null;
        }
        // 仅任务归属者可查看，防止遍历自增 id 读取他人同步结果
        return syncTaskMapper.selectOne(new LambdaQueryWrapper<SysSyncTask>()
                .eq(SysSyncTask::getId, taskId)
                .eq(SysSyncTask::getUserId, userId));
    }

    @Override
    public List<SysSyncTask> listTasks(Long userId) {
        if (userId == null) {
            return List.of();
        }
        return syncTaskMapper.selectList(new LambdaQueryWrapper<SysSyncTask>()
                .eq(SysSyncTask::getUserId, userId)
                .orderByDesc(SysSyncTask::getCreatedAt));
    }

    /**
     * 教师名按顿号拆分（也兼容逗号、中文分号），每位老师生成一条独立课程记录。
     * 课程名、courseCode、classCode、semester、schoolName 全部复用原课；仅 teacherName 不同。
     * 去掉末尾的"等"字；没有教师名时原样返回单条。
     */
    private List<ImportedCourseDTO> expandByTeachers(ImportedCourseDTO raw) {
        String teacher = raw.getTeacherName();
        if (!hasText(teacher)) {
            return List.of(raw);
        }
        String cleaned = teacher.trim().replaceAll("等$", "").trim();
        String[] names = cleaned.split("[、,，;；]");
        List<ImportedCourseDTO> result = new ArrayList<>();
        for (String name : names) {
            String t = name.trim();
            if (t.isEmpty()) {
                continue;
            }
            ImportedCourseDTO dto = new ImportedCourseDTO();
            dto.setCourseName(raw.getCourseName());
            dto.setSchoolName(raw.getSchoolName());
            dto.setSemester(raw.getSemester());
            dto.setCourseCode(raw.getCourseCode());
            dto.setClassCode(raw.getClassCode());
            dto.setTeacherName(t);
            result.add(dto);
        }
        return result.isEmpty() ? List.of(raw) : result;
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
