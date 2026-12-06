-- ============================================
-- 16_trip_reminder.sql — 行程提醒 + 站内通知
-- ============================================
USE `wenlv_tourism`;

-- 行程提醒表（用户设置的提醒计划）
CREATE TABLE IF NOT EXISTS `trip_reminder` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `trip_id` BIGINT DEFAULT NULL COMMENT '关联行程ID',
  `user_id` BIGINT NOT NULL COMMENT '设置提醒的用户ID',
  `user_name` VARCHAR(50) DEFAULT NULL COMMENT '用户昵称',
  `type` VARCHAR(20) NOT NULL DEFAULT 'CUSTOM' COMMENT 'TRIP_START出发提醒/ITINERARY每日行程/CUSTOM自定义',
  `title` VARCHAR(200) NOT NULL COMMENT '提醒标题',
  `content` VARCHAR(500) DEFAULT NULL COMMENT '提醒内容',
  `remind_time` DATETIME NOT NULL COMMENT '提醒时间',
  `advance_minutes` INT DEFAULT 0 COMMENT '提前分钟数（出发提醒用）',
  `trip_day` INT DEFAULT NULL COMMENT '行程第几天（每日行程提醒用）',
  `status` VARCHAR(20) NOT NULL DEFAULT 'pending' COMMENT 'pending待提醒/sent已提醒/cancelled已取消',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_time` (`user_id`, `remind_time`),
  KEY `idx_status_time` (`status`, `remind_time`),
  KEY `idx_trip` (`trip_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='行程提醒表';

-- 用户站内通知表（提醒触发后生成的通知，支持未读角标与弹窗）
CREATE TABLE IF NOT EXISTS `user_notification` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` BIGINT NOT NULL COMMENT '接收用户ID',
  `reminder_id` BIGINT DEFAULT NULL COMMENT '关联提醒ID',
  `type` VARCHAR(20) NOT NULL DEFAULT 'REMINDER' COMMENT '通知类型',
  `title` VARCHAR(200) NOT NULL COMMENT '通知标题',
  `content` VARCHAR(500) DEFAULT NULL COMMENT '通知内容',
  `trip_id` BIGINT DEFAULT NULL COMMENT '关联行程ID',
  `read_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '是否已读 0未读 1已读',
  `popup_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '是否已弹窗 0未弹 1已弹',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `read_time` DATETIME DEFAULT NULL COMMENT '已读时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_read` (`user_id`, `read_flag`),
  KEY `idx_user_popup` (`user_id`, `popup_flag`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户站内通知表';