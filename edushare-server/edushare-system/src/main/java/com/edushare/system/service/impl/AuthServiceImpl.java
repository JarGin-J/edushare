package com.edushare.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.security.jwt.JwtTokenProvider;
import com.edushare.security.session.UserSessionStore;
import com.edushare.storage.dto.StorageObjectResponse;
import com.edushare.storage.service.StorageService;
import com.edushare.system.dto.ChangePasswordRequest;
import com.edushare.system.dto.LoginRequest;
import com.edushare.system.dto.LoginResponse;
import com.edushare.system.dto.RegisterRequest;
import com.edushare.system.dto.UpdateProfileRequest;
import com.edushare.system.dto.UserInfoResponse;
import com.edushare.system.dto.AvatarReviewRequestedEvent;
import com.edushare.system.dto.AvatarReviewResultEvent;
import com.edushare.system.dto.UserKickedOutEvent;
import com.edushare.system.entity.EduSchool;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.EduSchoolMapper;
import com.edushare.system.mapper.SysUserMapper;
import com.edushare.system.service.AuthService;
import com.edushare.system.service.OperationLogService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Service;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;

/**
 * 用户认证与个人资料实现（FR-001~FR-005）。
 * 密码使用 bcrypt 哈希存储；登录签发 JWT；私有数据不写入日志。
 */
@Service
public class AuthServiceImpl implements AuthService {

    private final SysUserMapper userMapper;
    private final EduSchoolMapper schoolMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final StorageService storageService;
    private final OperationLogService operationLogService;
    private final UserSessionStore sessionStore;
    private final ApplicationEventPublisher eventPublisher;

    public AuthServiceImpl(SysUserMapper userMapper,
                           EduSchoolMapper schoolMapper,
                           PasswordEncoder passwordEncoder,
                           JwtTokenProvider jwtTokenProvider,
                           StorageService storageService,
                           OperationLogService operationLogService,
                           UserSessionStore sessionStore,
                           ApplicationEventPublisher eventPublisher) {
        this.userMapper = userMapper;
        this.schoolMapper = schoolMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.storageService = storageService;
        this.operationLogService = operationLogService;
        this.sessionStore = sessionStore;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void register(RegisterRequest request) {
        // 用户名唯一校验（含逻辑删除过滤），MVP .username 即账号标识
        Long exists = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, request.getUsername()));
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.USERNAME_EXISTS);
        }

        SysUser user = new SysUser();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setNickname(request.getNickname() == null || request.getNickname().isBlank()
                ? request.getUsername() : request.getNickname());
        user.setStatus(1);
        user.setDeleted(0);
        user.setRole("STUDENT"); // 注册用户默认学生；ADMIN 由运维在库内调整
        userMapper.insert(user);
        operationLogService.record(user.getId(), user.getUsername(), "认证", "注册", true, "注册成功");
    }

    @Override
    public LoginResponse login(LoginRequest request) {
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, request.getUsername())
                .eq(SysUser::getDeleted, 0)
                .last("LIMIT 1"));
        boolean ok = false;
        try {
            if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
                throw new BizException(ErrorCode.LOGIN_FAILED);
            }
            if (user.getStatus() == null || user.getStatus() != 1) {
                throw new BizException(ErrorCode.FORBIDDEN, "账号已被禁用");
            }
            ok = true;
            // 单端在线：新登录替换旧会话；App 空闲 7 天、Web 空闲 2 小时，有操作自动续期
            String platform = UserSessionStore.normalizePlatform(request.getPlatform());
            String deviceId = trimToNull(request.getDeviceId());
            UserSessionStore.SessionInfo previous = sessionStore.peek(user.getId());
            String sessionId = sessionStore.create(user.getId(), platform, deviceId);
            String token = jwtTokenProvider.createToken(user.getId(), sessionId, platform);
            String refreshToken = jwtTokenProvider.createRefreshToken(user.getId(), sessionId, platform);
            // 只有「另一台设备/另一端」登录才提醒并踢下线；同一设备重新登录只替换旧会话，不产生下线提醒
            if (previous != null && !sessionId.equals(previous.getSessionId())
                    && !isSameDevice(previous, platform, deviceId)) {
                eventPublisher.publishEvent(new UserKickedOutEvent(
                        user.getId(), user.getUsername(), request.getPlatform(),
                        clientIp(), LocalDateTime.now(ZoneId.of("Asia/Shanghai")).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")),
                        "账号已在" + platformName(request.getPlatform()) + "登录，同一账号仅允许单端在线", previous.getSessionId()));
            }
            return new LoginResponse(token, refreshToken, user.getId(), user.getUsername(),
                    user.getNickname(), user.getAvatar());
        } finally {
            // 登录成功/失败均留痕；失败时 user 可能为 null，账号取请求值，绝不记录密码
            operationLogService.record(user == null ? null : user.getId(), request.getUsername(),
                    "认证", "登录", ok, ok ? "登录成功" : "登录失败");
        }
    }

    /**
     * 判断本次登录是否与旧会话来自同一设备：
     * 同一登录端且设备标识一致（任一方未携带设备标识时按同设备处理，避免旧客户端/同设备重登误报）。
     */
    private boolean isSameDevice(UserSessionStore.SessionInfo previous, String platform, String deviceId) {
        if (previous == null) return true;
        String previousPlatform = UserSessionStore.normalizePlatform(previous.getPlatform());
        if (!previousPlatform.equalsIgnoreCase(platform)) return false;
        String previousDevice = previous.getDeviceId();
        if (previousDevice == null || previousDevice.isBlank() || deviceId == null || deviceId.isBlank()) {
            return true;
        }
        return previousDevice.equals(deviceId);
    }

    private String trimToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private String platformName(String platform) {
        if ("WEB".equalsIgnoreCase(platform)) return "Web 端";
        if ("APP".equalsIgnoreCase(platform)) return "App 端";
        return "其他设备";
    }

    /** 取登录请求来源 IP（优先 X-Forwarded-For，兼容 nginx 反代）。 */
    private String clientIp() {
        try {
            HttpServletRequest req = ((ServletRequestAttributes) RequestContextHolder.getRequestAttributes()).getRequest();
            String xff = req.getHeader("X-Forwarded-For");
            if (xff != null && !xff.isBlank()) return xff.split(",")[0].trim();
            String xri = req.getHeader("X-Real-IP");
            if (xri != null && !xri.isBlank()) return xri.trim();
            return req.getRemoteAddr();
        } catch (Exception e) {
            return "未知";
        }
    }

    @Override
    public LoginResponse refresh(String refreshToken) {
        if (refreshToken == null || !jwtTokenProvider.validateRefresh(refreshToken)) {
            throw new BizException(ErrorCode.TOKEN_INVALID, "刷新令牌无效或已过期");
        }
        Long userId = jwtTokenProvider.getUserId(refreshToken);
        String sid = jwtTokenProvider.getSessionId(refreshToken);
        String platform = UserSessionStore.normalizePlatform(jwtTokenProvider.getPlatform(refreshToken));
        if (sid != null && !sid.isBlank()) {
            // 校验并续期当前会话：只要在空闲时长内有操作，会话就会一直保持
            if (!sessionStore.touch(userId, sid, platform)) {
                throw new BizException(ErrorCode.TOKEN_INVALID, "登录状态已过期，请重新登录");
            }
        } else {
            // 兼容旧版无 sid 的刷新令牌：升级为独立会话
            sid = sessionStore.create(userId, platform, null);
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null || user.getDeleted() != null && user.getDeleted() == 1
                || user.getStatus() == null || user.getStatus() != 1) {
            throw new BizException(ErrorCode.TOKEN_INVALID, "账号不可用");
        }
        // 滑动续期：同时换发新的 access 与 refresh（App 7 天 / Web 2 小时）
        String token = jwtTokenProvider.createToken(user.getId(), sid, platform);
        String newRefreshToken = jwtTokenProvider.createRefreshToken(user.getId(), sid, platform);
        return new LoginResponse(token, newRefreshToken, user.getId(), user.getUsername(),
                user.getNickname(), user.getAvatar());
    }

    @Override
    public void logout(Long userId, String sessionId) {
        if (userId == null) return;
        // 多端并存：退出登录只作废当前设备会话，不影响其他设备
        if (sessionId != null && !sessionId.isBlank()) {
            sessionStore.invalidate(userId, sessionId);
        } else {
            sessionStore.invalidateAll(userId);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateProfile(Long userId, UpdateProfileRequest request) {
        SysUser user = new SysUser();
        user.setId(userId);
        user.setNickname(request.getNickname());
        user.setAvatar(request.getAvatar());
        user.setBio(request.getBio());
        userMapper.updateById(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String uploadAvatar(Long userId, org.springframework.web.multipart.MultipartFile file) {
        if (userId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        StorageObjectResponse stored = storageService.upload(userId, file, "avatar");
        eventPublisher.publishEvent(new AvatarReviewResultEvent(userId, "PENDING", null));
        eventPublisher.publishEvent(new AvatarReviewRequestedEvent(userId, stored.getUrl(), stored.getId()));
        // 仅返回待审核对象 URL，不写入 sys_user.avatar；AI 审核通过后才由 AvatarAutoReviewService 入库
        return stored.getUrl();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changePassword(Long userId, ChangePasswordRequest request) {
        SysUser user = userMapper.selectById(userId);
        boolean ok = false;
        try {
            if (user == null) {
                throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
            }
            if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
                throw new BizException(ErrorCode.BAD_REQUEST, "原密码不正确");
            }
            if (request.getOldPassword().equals(request.getNewPassword())) {
                throw new BizException(ErrorCode.BAD_REQUEST, "新密码不能与原密码相同");
            }
            SysUser update = new SysUser();
            update.setId(userId);
            update.setPassword(passwordEncoder.encode(request.getNewPassword()));
            userMapper.updateById(update);
            ok = true;
        } finally {
            operationLogService.record(userId, user == null ? null : user.getUsername(),
                    "认证", "修改密码", ok, ok ? "密码修改成功" : "密码修改失败");
        }
    }

    @Override
    public UserInfoResponse getProfile(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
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
            // 认证学校名称通过 mapper 读取（避免引入 knowledge 依赖造成循环）
            com.edushare.system.entity.EduSchool school = schoolMapper.selectById(user.getCertSchoolId());
            if (school != null) resp.setCertSchoolName(school.getSchoolName());
        }
        return resp;
    }
}
