package com.edushare.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.system.dto.UserBriefDto;
import com.edushare.system.entity.EduUserFollow;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.EduUserFollowMapper;
import com.edushare.system.mapper.SysUserMapper;
import com.edushare.system.service.UserSocialService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 用户搜索与关注关系实现 */
@Service
public class UserSocialServiceImpl implements UserSocialService {

    private final SysUserMapper userMapper;
    private final EduUserFollowMapper followMapper;

    public UserSocialServiceImpl(SysUserMapper userMapper, EduUserFollowMapper followMapper) {
        this.userMapper = userMapper;
        this.followMapper = followMapper;
    }

    @Override
    public List<UserBriefDto> searchUsers(Long currentUserId, String keyword, Boolean onlySchool) {
        LambdaQueryWrapper<SysUser> q = new LambdaQueryWrapper<>();
        q.eq(SysUser::getCertStatus, "CERTIFIED")
                .eq(SysUser::getStatus, 1)
                .ne(SysUser::getId, currentUserId);
        if (keyword != null && !keyword.isBlank()) {
            q.and(w -> w.like(SysUser::getNickname, keyword)
                    .or().like(SysUser::getUsername, keyword));
        }
        if (Boolean.TRUE.equals(onlySchool)) {
            // 本校过滤：按当前用户认证学校 id 过滤目标用户（sys_user.cert_school_id）
            if (currentUserId == null) return Collections.emptyList();
            SysUser current = userMapper.selectById(currentUserId);
            if (current == null || current.getCertSchoolId() == null) return Collections.emptyList();
            q.eq(SysUser::getCertSchoolId, current.getCertSchoolId());
        }
        q.last("LIMIT 50");
        List<SysUser> users = userMapper.selectList(q);
        List<UserBriefDto> result = new ArrayList<>();
        for (SysUser u : users) {
            result.add(toBrief(u));
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void follow(Long userId, Long targetUserId) {
        if (userId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        if (targetUserId == null) throw new BizException(ErrorCode.BAD_REQUEST, "目标用户不能为空");
        if (targetUserId.equals(userId)) throw new BizException(ErrorCode.BAD_REQUEST, "不能关注自己");
        SysUser target = userMapper.selectById(targetUserId);
        if (target == null) throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        Long exists = followMapper.selectCount(new LambdaQueryWrapper<EduUserFollow>()
                .eq(EduUserFollow::getUserId, userId)
                .eq(EduUserFollow::getTargetUserId, targetUserId));
        if (exists != null && exists > 0) return; // 幂等
        EduUserFollow f = new EduUserFollow();
        f.setUserId(userId);
        f.setTargetUserId(targetUserId);
        f.setCreatedAt(LocalDateTime.now());
        followMapper.insert(f);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unfollow(Long userId, Long targetUserId) {
        if (userId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        followMapper.delete(new LambdaQueryWrapper<EduUserFollow>()
                .eq(EduUserFollow::getUserId, userId)
                .eq(EduUserFollow::getTargetUserId, targetUserId));
    }

    @Override
    public boolean isFollowing(Long userId, Long targetUserId) {
        if (userId == null || targetUserId == null) return false;
        Long count = followMapper.selectCount(new LambdaQueryWrapper<EduUserFollow>()
                .eq(EduUserFollow::getUserId, userId)
                .eq(EduUserFollow::getTargetUserId, targetUserId));
        return count != null && count > 0;
    }

    @Override
    public List<UserBriefDto> listFollowing(Long userId, Boolean onlySchool) {
        if (userId == null) return Collections.emptyList();
        List<EduUserFollow> follows = followMapper.selectList(new LambdaQueryWrapper<EduUserFollow>()
                .eq(EduUserFollow::getUserId, userId)
                .orderByDesc(EduUserFollow::getCreatedAt));
        // 本校过滤：预先取当前用户认证学校 id
        Long currentSchoolId = null;
        if (Boolean.TRUE.equals(onlySchool)) {
            SysUser current = userMapper.selectById(userId);
            if (current == null || current.getCertSchoolId() == null) return Collections.emptyList();
            currentSchoolId = current.getCertSchoolId();
        }
        List<UserBriefDto> result = new ArrayList<>();
        for (EduUserFollow f : follows) {
            SysUser u = userMapper.selectById(f.getTargetUserId());
            // onlySchool=true 时仅保留认证学校 id 一致的用户
            if (u == null || (Boolean.TRUE.equals(onlySchool)
                    && !currentSchoolId.equals(u.getCertSchoolId()))) continue;
            result.add(toBrief(u));
        }
        return result;
    }

    @Override
    public List<UserBriefDto> listFollowers(Long userId) {
        if (userId == null) return Collections.emptyList();
        List<EduUserFollow> follows = followMapper.selectList(new LambdaQueryWrapper<EduUserFollow>()
                .eq(EduUserFollow::getTargetUserId, userId)
                .orderByDesc(EduUserFollow::getCreatedAt));
        List<UserBriefDto> result = new ArrayList<>();
        for (EduUserFollow f : follows) {
            SysUser u = userMapper.selectById(f.getUserId());
            if (u != null) result.add(toBrief(u));
        }
        return result;
    }

    private UserBriefDto toBrief(SysUser u) {
        UserBriefDto d = new UserBriefDto();
        d.setId(u.getId());
        d.setUsername(u.getUsername());
        d.setNickname(u.getNickname());
        d.setAvatar(u.getAvatar());
        d.setBio(u.getBio());
        d.setCertStatus(u.getCertStatus());
        d.setSchoolId(u.getCertSchoolId());
        return d;
    }
}
