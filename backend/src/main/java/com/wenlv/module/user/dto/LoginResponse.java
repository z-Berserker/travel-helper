package com.wenlv.module.user.dto;

import com.wenlv.module.user.entity.User;

/**
 * 登录响应。
 */
public record LoginResponse(String token, User user, boolean firstLogin) {
}