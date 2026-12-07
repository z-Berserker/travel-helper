package com.wenlv.module.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wenlv.module.user.entity.User;
import com.wenlv.module.user.mapper.UserMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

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
     * 账户注销（数据清理）：
     * 1) 释放用户名（唯一索引仍被旧行占用，先改名为保留占位符再逻辑删除，原名即可重新注册）；
     * 2) 逻辑删除账号（@TableLogic 使所有查询自动过滤，管理员用户列表不再显示，且登录鉴权立即失效）；
     * 3) 物理清理该用户名下的业务数据（角色关联、登录日志、AI 会话、行程、提醒、通知、评论、打卡）。
     * 用户库与文旅库部署在同一 MySQL 实例，文旅库表通过库名前缀跨库访问。
     */
    public void deactivateUser(Long userId, String nickname) {
        jdbcTemplate.update("UPDATE sys_user SET username = CONCAT(username, '__deleted__', id), update_time = NOW() "
                + "WHERE id = ? AND deleted = 0", userId);
        userMapper.deleteById(userId);
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id = ?", userId);
        jdbcTemplate.update("DELETE FROM sys_login_log WHERE user_id = ?", userId);

        // AI 会话与消息
        jdbcTemplate.update("DELETE FROM wenlv_tourism.ai_message WHERE session_id IN "
                + "(SELECT id FROM wenlv_tourism.ai_session WHERE user_id = ?)", userId);
        jdbcTemplate.update("DELETE FROM wenlv_tourism.ai_session WHERE user_id = ?", userId);

        // 用户创建的协作行程：级联删除行程及其成员、候选、投票、聊天、费用、结算
        List<Long> tripIds = jdbcTemplate.queryForList(
                "SELECT id FROM wenlv_tourism.trip WHERE creator_id = ?", Long.class, userId);
        if (!tripIds.isEmpty()) {
            String inSql = tripIds.stream().map(String::valueOf)
                    .collect(Collectors.joining(",", "(", ")"));
            jdbcTemplate.update("DELETE FROM wenlv_tourism.trip_member WHERE trip_id IN " + inSql);
            jdbcTemplate.update("DELETE FROM wenlv_tourism.trip_item WHERE trip_id IN " + inSql);
            jdbcTemplate.update("DELETE FROM wenlv_tourism.trip_vote WHERE trip_id IN " + inSql);
            jdbcTemplate.update("DELETE FROM wenlv_tourism.trip_chat WHERE trip_id IN " + inSql);
            jdbcTemplate.update("DELETE FROM wenlv_tourism.expense WHERE trip_id IN " + inSql);
            jdbcTemplate.update("DELETE FROM wenlv_tourism.expense_settlement WHERE trip_id IN " + inSql);
            jdbcTemplate.update("DELETE FROM wenlv_tourism.trip WHERE id IN " + inSql);
        }
        // 参与的他人行程：仅移除本人成员资格及本人的投票、聊天
        jdbcTemplate.update("DELETE FROM wenlv_tourism.trip_member WHERE user_id = ?", userId);
        jdbcTemplate.update("DELETE FROM wenlv_tourism.trip_vote WHERE user_name = ?", nickname);
        jdbcTemplate.update("DELETE FROM wenlv_tourism.trip_chat WHERE user_name = ?", nickname);

        // 行程提醒与站内通知
        jdbcTemplate.update("DELETE FROM wenlv_tourism.trip_reminder WHERE user_id = ?", userId);
        jdbcTemplate.update("DELETE FROM wenlv_tourism.user_notification WHERE user_id = ?", userId);

        // 景区评论与打卡足迹
        jdbcTemplate.update("DELETE FROM wenlv_tourism.attraction_review WHERE user_id = ?", userId);
        jdbcTemplate.update("DELETE FROM wenlv_tourism.attraction_visit WHERE user_id = ?", userId);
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