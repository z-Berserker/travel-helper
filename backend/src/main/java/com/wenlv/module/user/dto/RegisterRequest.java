package com.wenlv.module.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 用户注册请求。
 * 参考 GitHub 文旅项目的注册流程：账号唯一、密码加密、默认普通用户角色。
 */
public record RegisterRequest(
        @NotBlank(message = "请输入账号")
        @Pattern(regexp = "^[a-zA-Z][a-zA-Z0-9_]{3,19}$",
                message = "账号需为 4-20 位，字母开头，可包含数字和下划线")
        String username,

        @NotBlank(message = "请输入密码")
        @Size(min = 6, max = 32, message = "密码长度需为 6~32 位")
        String password,

        @NotBlank(message = "请再次输入密码")
        String confirmPassword,

        @Size(max = 50, message = "昵称不能超过 50 个字符")
        String nickname,

        @Size(max = 64, message = "邀请码长度不正确")
        String inviteCode) {
}