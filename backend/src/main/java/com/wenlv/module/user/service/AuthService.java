package com.wenlv.module.user.service;

import com.wenlv.cache.CacheService;
import com.wenlv.common.BusinessException;
import com.wenlv.module.user.dto.ChangePasswordRequest;
import com.wenlv.module.user.dto.LoginRequest;
import com.wenlv.module.user.dto.LoginResponse;
import com.wenlv.module.user.dto.RegisterRequest;
import com.wenlv.module.user.entity.LoginLog;
import com.wenlv.module.user.entity.User;
import com.wenlv.module.user.mapper.LoginLogMapper;
import com.wenlv.security.JwtUtil;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Set;

/**
 * 认证服务：登录、改密、退出与登录日志。
 */
@Service
public class AuthService {

    private static final Set<String> RESERVED_USERNAMES =
            Set.of("admin", "root", "system", "administrator");

    private final UserService userService;
    private final LoginLogMapper loginLogMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final CacheService cacheService;
    /** 注册邀请码：非空时要求注册必须携带正确邀请码，用于公网演示挡掉陌生注册 */
    private final String registerInviteCode;

    public AuthService(UserService userService,
                       LoginLogMapper loginLogMapper,
                       PasswordEncoder passwordEncoder,
                       JwtUtil jwtUtil,
                       CacheService cacheService,
                       @Value("${app.register.invite-code:}") String registerInviteCode) {
        this.userService = userService;
        this.loginLogMapper = loginLogMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.cacheService = cacheService;
        this.registerInviteCode = registerInviteCode;
    }

    public LoginResponse login(LoginRequest request, HttpServletRequest httpRequest) {
        User user = userService.findByUsername(request.username());
        if (user == null) {
            // 防"用户名枚举"时间侧信道：用户不存在时也对虚拟哈希做一次 BCrypt 校验，
            // 保证"用户不存在"与"密码错误"的响应耗时一致
            passwordEncoder.matches(request.password(),
                    "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy");
        }
        if (user == null || !passwordEncoder.matches(request.password(), user.getPassword())) {
            saveLog(user, request.username(), false, "用户名或密码错误", httpRequest);
            throw new BusinessException(1001, "用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            saveLog(user, request.username(), false, "账号已禁用", httpRequest);
            throw new BusinessException(1002, "账号已禁用，请联系管理员");
        }
        userService.updateLoginTime(user.getId());
        user.setLastLoginTime(LocalDateTime.now());
        user.setRoles(userService.findRoleCodes(user.getId()));
        String token = jwtUtil.generate(user);
        saveLog(user, user.getUsername(), true, "登录成功", httpRequest);
        boolean firstLogin = user.getFirstLogin() != null && user.getFirstLogin() == 1;
        return new LoginResponse(token, user, firstLogin);
    }

    public LoginResponse register(RegisterRequest request) {
        if (StringUtils.hasText(registerInviteCode)) {
            String provided = request.inviteCode() == null ? "" : request.inviteCode().trim();
            if (!registerInviteCode.equals(provided)) {
                throw new BusinessException(403, "注册邀请码错误，请联系管理员获取");
            }
        }
        if (!request.password().equals(request.confirmPassword())) {
            throw new BusinessException(400, "两次输入的密码不一致");
        }
        String username = request.username().trim();
        if (RESERVED_USERNAMES.contains(username.toLowerCase())) {
            throw new BusinessException(400, "该账号为系统保留账号");
        }
        if (userService.findByUsername(username) != null) {
            throw new BusinessException(400, "账号已存在");
        }

        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setNickname(StringUtils.hasText(request.nickname()) ? request.nickname().trim() : username);
        user.setStatus(1);
        user.setFirstLogin(0);
        user.setCreateTime(LocalDateTime.now());
        user.setUpdateTime(LocalDateTime.now());
        user.setDeleted(0);

        try {
            userService.createRegisteredUser(user);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(400, "账号已存在");
        }

        user.setRoles(userService.findRoleCodes(user.getId()));
        String token = jwtUtil.generate(user);
        return new LoginResponse(token, user, false);
    }

    public void changePassword(User currentUser, ChangePasswordRequest request) {
        User user = userService.findById(currentUser.getId());
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }
        if (!passwordEncoder.matches(request.oldPassword(), user.getPassword())) {
            throw new BusinessException(400, "原密码错误");
        }
        if (request.oldPassword().equals(request.newPassword())) {
            throw new BusinessException(400, "新密码不能与原密码相同");
        }
        userService.updatePassword(user.getId(), passwordEncoder.encode(request.newPassword()));
    }

    public void logout(String authorizationHeader) {
        if (!StringUtils.hasText(authorizationHeader) || !authorizationHeader.startsWith("Bearer ")) {
            return;
        }
        String token = authorizationHeader.substring(7);
        try {
            Claims claims = jwtUtil.parse(token);
            long ttl = claims.getExpiration().getTime() - System.currentTimeMillis();
            if (ttl > 0) {
                cacheService.set("jwt:blacklist:" + token, "1", Duration.ofMillis(ttl));
            }
        } catch (Exception ignored) {
            // token 已失效时无需再拉黑
        }
    }

    /**
     * 账户注销：普通用户可自行注销，管理员不可注销。
     * 注销后账号逻辑删除（管理员用户列表不再显示、登录立即失效），
     * 用户名被释放可供重新注册，名下业务数据一并清理。
     */
    public void deactivate(User currentUser) {
        String username = currentUser.getUsername();
        if (username != null && RESERVED_USERNAMES.contains(username.toLowerCase())) {
            throw new BusinessException(400, "管理员账号不可注销");
        }
        if (userService.findRoleCodes(currentUser.getId()).contains("ADMIN")) {
            throw new BusinessException(400, "管理员账号不可注销");
        }
        String nickname = StringUtils.hasText(currentUser.getNickname())
                ? currentUser.getNickname() : currentUser.getUsername();
        userService.deactivateUser(currentUser.getId(), nickname);
    }

    private void saveLog(User user, String username, boolean success, String message,
                         HttpServletRequest request) {
        LoginLog log = new LoginLog();
        log.setUserId(user == null ? null : user.getId());
        log.setUsername(username);
        log.setIp(clientIp(request));
        String ua = request.getHeader("User-Agent");
        log.setUserAgent(ua != null && ua.length() > 255 ? ua.substring(0, 255) : ua);
        log.setSuccess(success ? 1 : 0);
        log.setMessage(message);
        log.setLoginTime(LocalDateTime.now());
        loginLogMapper.insert(log);
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}