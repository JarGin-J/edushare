package com.edushare.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.security.jwt.JwtTokenProvider;
import com.edushare.system.dto.LoginRequest;
import com.edushare.system.dto.LoginResponse;
import com.edushare.system.dto.UserInfoResponse;
import com.edushare.system.entity.EduSchool;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.EduSchoolMapper;
import com.edushare.system.mapper.SysUserMapper;
import com.edushare.system.service.AuthService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** B 端管理员认证实现：BCrypt 校验密码，签发 JWT，无状态登录。 */
@Service
public class AuthServiceImpl implements AuthService {

    private final SysUserMapper userMapper;
    private final EduSchoolMapper schoolMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthServiceImpl(SysUserMapper userMapper,
                           EduSchoolMapper schoolMapper,
                           PasswordEncoder passwordEncoder,
                           JwtTokenProvider jwtTokenProvider) {
        this.userMapper = userMapper;
        this.schoolMapper = schoolMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Override
    public LoginResponse login(LoginRequest request) {
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, request.getUsername())
                .eq(SysUser::getDeleted, 0)
                .last("LIMIT 1"));
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BizException(ErrorCode.LOGIN_FAILED);
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BizException(ErrorCode.FORBIDDEN, "账号已被禁用");
        }
        return buildResponse(user);
    }

    @Override
    public LoginResponse refresh(String refreshToken) {
        if (refreshToken == null || !jwtTokenProvider.validateRefresh(refreshToken)) {
            throw new BizException(ErrorCode.TOKEN_INVALID, "刷新令牌无效或已过期");
        }
        Long userId = jwtTokenProvider.getUserId(refreshToken);
        SysUser user = userMapper.selectById(userId);
        if (user == null || (user.getDeleted() != null && user.getDeleted() == 1)
                || user.getStatus() == null || user.getStatus() != 1) {
            throw new BizException(ErrorCode.TOKEN_INVALID, "账号不可用");
        }
        return buildResponse(user);
    }

    private LoginResponse buildResponse(SysUser user) {
        String token = jwtTokenProvider.createToken(user.getId());
        String refreshToken = jwtTokenProvider.createRefreshToken(user.getId());
        return new LoginResponse(token, refreshToken, user.getId(), user.getUsername(),
                user.getNickname(), user.getAvatar());
    }

    @Override
    public UserInfoResponse getProfile(Long userId) {
        if (userId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        SysUser user = userMapper.selectById(userId);
        if (user == null) throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        UserInfoResponse resp = new UserInfoResponse();
        resp.setId(user.getId());
        resp.setUsername(user.getUsername());
        resp.setNickname(user.getNickname());
        resp.setAvatar(user.getAvatar());
        // 认证用户的学校以 cert_school_id（edu_school.id）为准，兼容历史 school_id 为空的数据
        resp.setSchoolId(user.getSchoolId() != null ? user.getSchoolId() : user.getCertSchoolId());
        resp.setBio(user.getBio());
        resp.setRole(user.getRole());
        resp.setCertStatus(user.getCertStatus());
        if (user.getCertSchoolId() != null) {
            EduSchool school = schoolMapper.selectById(user.getCertSchoolId());
            if (school != null) resp.setCertSchoolName(school.getSchoolName());
        }
        return resp;
    }
}
