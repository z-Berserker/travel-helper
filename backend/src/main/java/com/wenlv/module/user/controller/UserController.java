package com.wenlv.module.user.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wenlv.common.BusinessException;
import com.wenlv.common.PageResult;
import com.wenlv.common.Result;
import com.wenlv.module.user.entity.User;
import com.wenlv.module.user.mapper.UserMapper;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户管理接口。
 */
@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserMapper userMapper;

    public UserController(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @GetMapping
    public Result<PageResult<User>> page(@RequestParam(defaultValue = "1") long page,
                                         @RequestParam(defaultValue = "10") long size) {
        Page<User> pager = new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 100));
        IPage<User> result = userMapper.selectPage(pager,
                new LambdaQueryWrapper<User>().orderByDesc(User::getId));
        return Result.ok(PageResult.of(result));
    }

    @PutMapping("/{id}/status")
    public Result<Void> updateStatus(@PathVariable Long id,
                                     @RequestParam Integer status,
                                     @AuthenticationPrincipal User currentUser) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(400, "状态值只能为 0 或 1");
        }
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }
        if (status == 0) {
            if ("admin".equalsIgnoreCase(user.getUsername())) {
                throw new BusinessException(400, "不能禁用管理员账号 admin");
            }
            if (currentUser != null && currentUser.getId().equals(id)) {
                throw new BusinessException(400, "不能禁用当前登录账号");
            }
        }
        User update = new User();
        update.setId(id);
        update.setStatus(status);
        userMapper.updateById(update);
        return Result.ok();
    }
}