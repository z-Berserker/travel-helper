package com.wenlv.module.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wenlv.module.user.entity.User;
import com.wenlv.module.user.mapper.UserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户服务：负责初始化管理员账号与基础查询。
 */
@Service
public class UserService implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;

    public UserService(UserMapper userMapper, PasswordEncoder passwordEncoder, JdbcTemplate jdbcTemplate) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        User admin = findByUsername("admin");
        if (admin == null) {
            User user = new User();
            user.setUsername("admin");
            user.setPassword(passwordEncoder.encode("123456"));
            user.setNickname("系统管理员");
            user.setStatus(1);
            user.setFirstLogin(1);
            user.setCreateTime(LocalDateTime.now());
            user.setUpdateTime(LocalDateTime.now());
            user.setDeleted(0);
            userMapper.insert(user);
            jdbcTemplate.update("INSERT IGNORE INTO sys_user_role (user_id, role_id, create_time, update_time, deleted) "
                    + "SELECT ?, id, NOW(), NOW(), 0 FROM sys_role WHERE role_code = 'ADMIN' AND deleted = 0", user.getId());
            log.info("已初始化管理员账号 admin，首次登录需修改密码");
        } else if (admin.getStatus() == null || admin.getStatus() != 1) {
            User update = new User();
            update.setId(admin.getId());
            update.setStatus(1);
            update.setUpdateTime(LocalDateTime.now());
            userMapper.updateById(update);
            log.warn("检测到管理员账号 admin 被禁用，已自动恢复启用状态");
        } else {
            log.info("管理员账号已存在，跳过初始化");
        }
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