package com.wenlv.module.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wenlv.module.user.entity.User;
import com.wenlv.module.user.mapper.UserMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户服务：基础查询与账号维护。
 * 不在启动时自动创建默认管理员；数据库中已有的管理员账号可直接登录。
 */
@Service
public class UserService {

    private final UserMapper userMapper;
    private final JdbcTemplate jdbcTemplate;

    public UserService(UserMapper userMapper, JdbcTemplate jdbcTemplate) {
        this.userMapper = userMapper;
        this.jdbcTemplate = jdbcTemplate;
    }

    public User findByUsername(String username) {
        return userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username)
                .last("limit 1"));
    }

    /**
     * 创建注册用户，并关联默认的 VISITOR 角色。
     */
    public void createRegisteredUser(User user) {
        userMapper.insert(user);
        jdbcTemplate.update("INSERT IGNORE INTO sys_user_role (user_id, role_id, create_time, update_time, deleted) "
                + "SELECT ?, id, NOW(), NOW(), 0 FROM sys_role WHERE role_code = 'VISITOR' AND deleted = 0", user.getId());
    }

    public User findById(Long id) {
        return userMapper.selectById(id);
    }

    /**
     * 查询用户角色编码，例如 ADMIN、VISITOR。
     */
    public List<String> findRoleCodes(Long userId) {
        return jdbcTemplate.queryForList(
                "SELECT r.role_code FROM sys_role r "
                        + "JOIN sys_user_role ur ON ur.role_id = r.id "
                        + "WHERE ur.user_id = ? AND ur.deleted = 0 AND r.deleted = 0",
                String.class, userId);
    }

    public void updatePassword(Long userId, String encodedPassword) {
        User user = new User();
        user.setId(userId);
        user.setPassword(encodedPassword);
        user.setFirstLogin(0);
        user.setUpdateTime(LocalDateTime.now());
        userMapper.updateById(user);
    }

    public void updateLoginTime(Long userId) {
        User user = new User();
        user.setId(userId);
        user.setLastLoginTime(LocalDateTime.now());
        user.setUpdateTime(LocalDateTime.now());
        userMapper.updateById(user);
    }
}