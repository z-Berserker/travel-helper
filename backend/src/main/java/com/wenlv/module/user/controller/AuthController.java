package com.wenlv.module.user.controller;

import com.wenlv.common.Result;
import com.wenlv.module.user.dto.ChangePasswordRequest;
import com.wenlv.module.user.dto.LoginRequest;
import com.wenlv.module.user.dto.LoginResponse;
import com.wenlv.module.user.dto.RegisterRequest;
import com.wenlv.module.user.entity.User;
import com.wenlv.module.user.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口。
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request,
                                       HttpServletRequest httpRequest) {
        return Result.ok(authService.login(request, httpRequest));
    }

    @PostMapping("/register")
    public Result<LoginResponse> register(@Valid @RequestBody RegisterRequest request) {
        return Result.ok(authService.register(request));
    }

    @GetMapping("/me")
    public Result<User> me(@AuthenticationPrincipal User user) {
        return Result.ok(user);
    }

    @PostMapping("/change-password")
    public Result<Void> changePassword(@AuthenticationPrincipal User user,
                                       @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(user, request);
        return Result.ok();
    }

    @PostMapping("/logout")
    public Result<Void> logout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        authService.logout(authorization);
        return Result.ok();
    }

    @PostMapping("/deactivate")
    public Result<Void> deactivate(@AuthenticationPrincipal User user,
                                   @RequestHeader(value = "Authorization", required = false) String authorization) {
        authService.deactivate(user);
        // 注销成功后立即拉黑当前 token，前端引导回登录页
        authService.logout(authorization);
        return Result.ok();
    }
}