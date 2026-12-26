package com.edushare.course.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.common.page.PageResult;
import com.edushare.course.entity.EduCourse;
import com.edushare.course.entity.EduCourseChapter;
import com.edushare.course.entity.EduCourseMember;
import com.edushare.course.entity.EduCourseOffering;
import com.edushare.course.mapper.EduCourseChapterMapper;
import com.edushare.course.mapper.EduCourseMapper;
import com.edushare.course.mapper.EduCourseMemberMapper;
import com.edushare.course.mapper.EduCourseOfferingMapper;
import com.edushare.course.service.CourseService;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.SysUserMapper;
import com.edushare.storage.dto.StorageObjectResponse;
import com.edushare.storage.service.StorageService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 课程空间业务实现（FR-014~FR-018）。
 * 说明：未引入 MyBatis-Plus 分页插件，列表采用内存分页，数据量小的教学场景足够。
 */
@Service
public class CourseServiceImpl implements CourseService {

    private final EduCourseOfferingMapper offeringMapper;
    private final EduCourseMemberMapper memberMapper;
    private final EduCourseChapterMapper chapterMapper;
    private final EduCourseMapper courseMapper;
    private final StorageService storageService;
    private final SysUserMapper userMapper;

    public CourseServiceImpl(EduCourseOfferingMapper offeringMapper,
                             EduCourseMemberMapper memberMapper,
                             EduCourseChapterMapper chapterMapper,
                             EduCourseMapper courseMapper,
                             StorageService storageService,
                             SysUserMapper userMapper) {
        this.offeringMapper = offeringMapper;
        this.memberMapper = memberMapper;
        this.chapterMapper = chapterMapper;
        this.courseMapper = courseMapper;
        this.storageService = storageService;
        this.userMapper = userMapper;
    }

    /** 批量填充开课实例的课程名（课程名在 edu_course 表，非开课实例表）。 */
    private void fillCourseNames(List<EduCourseOffering> offerings) {
        if (offerings == null || offerings.isEmpty()) {
            return;
        }
        List<Long> courseIds = offerings.stream()
                .map(EduCourseOffering::getCourseId)
                .filter(id -> id != null)
                .distinct()
                .collect(Collectors.toList());
        if (courseIds.isEmpty()) {
            return;
        }
        List<EduCourse> courses = courseMapper.selectBatchIds(courseIds);
        Map<Long, EduCourse> byId = courses.stream()
                .collect(Collectors.toMap(EduCourse::getId, Function.identity(), (a, b) -> a));
        for (EduCourseOffering offering : offerings) {
            EduCourse course = byId.get(offering.getCourseId());
            if (course != null) {
                offering.setCourseName(course.getCourseName());
            }
        }
    }

    @Override
    public PageResult<EduCourseOffering> listJoinedCourses(Long userId, Integer page, Integer size) {
        int p = (page == null || page < 1) ? 1 : page;
        int s = (size == null || size < 1) ? 20 : size;

        LambdaQueryWrapper<EduCourseMember> mq = new LambdaQueryWrapper<>();
        mq.eq(EduCourseMember::getUserId, userId)
          .eq(EduCourseMember::getStatus, 1)
          .orderByDesc(EduCourseMember::getJoinedAt);
        List<EduCourseMember> members = memberMapper.selectList(mq);
        if (members.isEmpty()) {
            return PageResult.of(List.of(), 0, p, s);
        }

        List<Long> offeringIds = members.stream()
                .map(EduCourseMember::getOfferingId)
                .distinct()
                .collect(Collectors.toList());

        LambdaQueryWrapper<EduCourseOffering> oq = new LambdaQueryWrapper<EduCourseOffering>()
                .in(EduCourseOffering::getId, offeringIds)
                .eq(EduCourseOffering::getStatus, 1) // 归档课程(status=2)不出现在"我加入的课程"
                .orderByDesc(EduCourseOffering::getId);
        // 物理分页：由 MyBatis-Plus 分页插件下推 LIMIT/OFFSET，避免全表查询后内存 subList
        Page<EduCourseOffering> pageResult = offeringMapper.selectPage(new Page<>(p, s), oq);
        List<EduCourseOffering> pageItems = pageResult.getRecords();
        long total = pageResult.getTotal();
        fillCourseNames(pageItems);
        return PageResult.of(pageItems, total, p, s);
    }

    @Override
    public PageResult<EduCourseOffering> listAllCourses(Long userId, Integer page, Integer size, Boolean onlySchool) {
        int p = (page == null || page < 1) ? 1 : page;
        int s = (size == null || size < 1) ? 20 : size;

        // onlySchool=true 时取当前用户认证学校；未认证/取不到用户则跳过过滤，避免误伤
        Long certSchoolId = null;
        if (Boolean.TRUE.equals(onlySchool) && userId != null) {
            SysUser user = userMapper.selectById(userId);
            certSchoolId = user == null ? null : user.getCertSchoolId();
        }

        // 全部正常状态开课实例（含归档之外），按 id 倒序
        LambdaQueryWrapper<EduCourseOffering> oq = new LambdaQueryWrapper<EduCourseOffering>()
                .eq(EduCourseOffering::getStatus, 1)
                .orderByDesc(EduCourseOffering::getId);
        if (certSchoolId != null) {
            oq.eq(EduCourseOffering::getSchoolId, certSchoolId);
        }
        // 物理分页：由 MyBatis-Plus 分页插件下推 LIMIT/OFFSET
        Page<EduCourseOffering> pageResult = offeringMapper.selectPage(new Page<>(p, s), oq);
        List<EduCourseOffering> pageItems = pageResult.getRecords();
        long total = pageResult.getTotal();
        fillCourseNames(pageItems);
        fillJoined(userId, pageItems);
        return PageResult.of(pageItems, total, p, s);
    }

    /** 按当前用户的成员关系填充 joined 标记（status=1 视为已加入）。 */
    private void fillJoined(Long userId, List<EduCourseOffering> offerings) {
        if (offerings == null || offerings.isEmpty()) {
            return;
        }
        if (userId == null) {
            for (EduCourseOffering o : offerings) {
                o.setJoined(false);
            }
            return;
        }
        List<Long> ids = offerings.stream()
                .map(EduCourseOffering::getId)
                .filter(id -> id != null)
                .collect(Collectors.toList());
        List<EduCourseMember> members = memberMapper.selectList(new LambdaQueryWrapper<EduCourseMember>()
                .eq(EduCourseMember::getUserId, userId)
                .eq(EduCourseMember::getStatus, 1)
                .in(EduCourseMember::getOfferingId, ids));
        java.util.Set<Long> joinedIds = members.stream()
                .map(EduCourseMember::getOfferingId)
                .collect(Collectors.toSet());
        for (EduCourseOffering o : offerings) {
            o.setJoined(joinedIds.contains(o.getId()));
        }
    }

    @Override
    public EduCourseOffering getCourseDetail(Long offeringId, Long userId) {
        EduCourseOffering offering = offeringMapper.selectById(offeringId);
        if (offering == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "课程不存在");
        }
        fillCourseNames(List.of(offering));
        // 详情页也要按当前用户回填 joined，否则已加入的课程在详情页仍显示"加入课程"
        fillJoined(userId, List.of(offering));
        return offering;
    }

    @Override
    public List<EduCourseChapter> listChapters(Long offeringId) {
        LambdaQueryWrapper<EduCourseChapter> q = new LambdaQueryWrapper<>();
        q.eq(EduCourseChapter::getOfferingId, offeringId)
         .orderByAsc(EduCourseChapter::getSortOrder);
        return chapterMapper.selectList(q);
    }

    @Override
    public int countMembers(Long offeringId) {
        LambdaQueryWrapper<EduCourseMember> q = new LambdaQueryWrapper<>();
        q.eq(EduCourseMember::getOfferingId, offeringId)
         .eq(EduCourseMember::getStatus, 1);
        Long count = memberMapper.selectCount(q);
        return count == null ? 0 : count.intValue();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void joinCourse(Long userId, Long offeringId, String joinSource) {
        EduCourseOffering offering = offeringMapper.selectById(offeringId);
        if (offering == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "课程开课实例不存在");
        }
        LambdaQueryWrapper<EduCourseMember> q = new LambdaQueryWrapper<>();
        q.eq(EduCourseMember::getOfferingId, offeringId)
         .eq(EduCourseMember::getUserId, userId);
        EduCourseMember existing = memberMapper.selectOne(q);

        if (existing != null) {
            if (existing.getStatus() != null && existing.getStatus() == 1) {
                return; // 已加入，幂等返回
            }
            // 曾退出：恢复成员关系，不新增行（保留历史，避免唯一键冲突）
            existing.setStatus(1);
            existing.setJoinSource(joinSource);
            existing.setJoinedAt(LocalDateTime.now());
            memberMapper.updateById(existing);
            return;
        }

        EduCourseMember member = new EduCourseMember();
        member.setOfferingId(offeringId);
        member.setUserId(userId);
        member.setJoinSource(joinSource);
        member.setJoinedAt(LocalDateTime.now());
        member.setStatus(1);
        memberMapper.insert(member);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void leaveCourse(Long userId, Long offeringId) {
        LambdaQueryWrapper<EduCourseMember> q = new LambdaQueryWrapper<>();
        q.eq(EduCourseMember::getOfferingId, offeringId)
         .eq(EduCourseMember::getUserId, userId);
        EduCourseMember member = memberMapper.selectOne(q);
        if (member == null || (member.getStatus() != null && member.getStatus() == 2)) {
            throw new BizException(ErrorCode.NOT_COURSE_MEMBER);
        }
        // 逻辑退出：仅改成员状态，不删除记录，已入库知识内容不受影响
        member.setStatus(2);
        memberMapper.updateById(member);
    }

    @Override
    public void assertMember(Long userId, Long offeringId) {
        if (userId == null || offeringId == null) {
            throw new BizException(ErrorCode.NOT_COURSE_MEMBER);
        }
        LambdaQueryWrapper<EduCourseMember> q = new LambdaQueryWrapper<>();
        q.eq(EduCourseMember::getOfferingId, offeringId)
         .eq(EduCourseMember::getUserId, userId)
         .eq(EduCourseMember::getStatus, 1);
        Long count = memberMapper.selectCount(q);
        if (count == null || count == 0) {
            throw new BizException(ErrorCode.NOT_COURSE_MEMBER);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String uploadCourseCover(Long userId, Long courseId, org.springframework.web.multipart.MultipartFile file) {
        if (userId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        EduCourse course = courseMapper.selectById(courseId);
        if (course == null) throw new BizException(ErrorCode.NOT_FOUND, "课程不存在");
        requireCourseMemberByCourse(userId, courseId);
        StorageObjectResponse stored = storageService.upload(userId, file, "course_intro");
        course.setCoverUrl(stored.getUrl());
        courseMapper.updateById(course);
        return stored.getUrl();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String uploadOfferingCover(Long userId, Long offeringId, org.springframework.web.multipart.MultipartFile file) {
        if (userId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        EduCourseOffering offering = offeringMapper.selectById(offeringId);
        if (offering == null) throw new BizException(ErrorCode.NOT_FOUND, "开课实例不存在");
        requireCourseMember(userId, offeringId);
        StorageObjectResponse stored = storageService.upload(userId, file, "course_intro");
        offering.setCoverUrl(stored.getUrl());
        offeringMapper.updateById(offering);
        return stored.getUrl();
    }

    /** 课程主体封面权限：对该课程任一开课实例有活跃成员身份即可上传。 */
    private void requireCourseMemberByCourse(Long userId, Long courseId) {
        List<EduCourseOffering> offerings = offeringMapper.selectList(new LambdaQueryWrapper<EduCourseOffering>()
                .eq(EduCourseOffering::getCourseId, courseId)
                .eq(EduCourseOffering::getStatus, 1));
        if (offerings == null || offerings.isEmpty()) return;
        List<Long> offeringIds = offerings.stream().map(EduCourseOffering::getId).collect(Collectors.toList());
        Long count = memberMapper.selectCount(new LambdaQueryWrapper<EduCourseMember>()
                .in(EduCourseMember::getOfferingId, offeringIds)
                .eq(EduCourseMember::getUserId, userId)
                .eq(EduCourseMember::getStatus, 1));
        if (count == null || count == 0) {
            throw new BizException(ErrorCode.NOT_COURSE_MEMBER, "仅课程成员可上传课程封面");
        }
    }

    /** 封面上传权限：仅该开课实例的活跃成员可上传（无独立课程管理员角色时的最小门槛）。 */
    private void requireCourseMember(Long userId, Long offeringId) {
        Long count = memberMapper.selectCount(new LambdaQueryWrapper<EduCourseMember>()
                .eq(EduCourseMember::getOfferingId, offeringId)
                .eq(EduCourseMember::getUserId, userId)
                .eq(EduCourseMember::getStatus, 1));
        if (count == null || count == 0) {
            throw new BizException(ErrorCode.NOT_COURSE_MEMBER, "仅课程成员可上传课程封面");
        }
    }
}
