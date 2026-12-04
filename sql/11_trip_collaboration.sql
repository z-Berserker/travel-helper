-- ============================================
-- 11_trip_collaboration.sql — 多人协作行程
-- ============================================
USE `wenlv_tourism`;

-- 行程表
CREATE TABLE IF NOT EXISTS `trip` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `title` VARCHAR(200) NOT NULL COMMENT '行程标题',
  `city` VARCHAR(50) DEFAULT NULL COMMENT '目的地城市',
  `start_date` DATE DEFAULT NULL COMMENT '出发日期',
  `end_date` DATE DEFAULT NULL COMMENT '返回日期',
  `creator_id` BIGINT NOT NULL COMMENT '创建者用户ID',
  `creator_name` VARCHAR(50) DEFAULT NULL COMMENT '创建者昵称',
  `share_code` VARCHAR(32) NOT NULL COMMENT '分享码',
  `status` VARCHAR(20) DEFAULT 'planning' COMMENT 'planning/voting/finalized/ongoing/completed',
  `max_members` INT DEFAULT 10 COMMENT '最大成员数',
  `description` VARCHAR(500) DEFAULT NULL COMMENT '行程描述',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_share_code` (`share_code`),
  KEY `idx_creator` (`creator_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='协作行程表';

-- 行程成员表
CREATE TABLE IF NOT EXISTS `trip_member` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `trip_id` BIGINT NOT NULL COMMENT '行程ID',
  `user_id` BIGINT DEFAULT NULL COMMENT '用户ID',
  `user_name` VARCHAR(50) NOT NULL COMMENT '成员昵称',
  `role` VARCHAR(20) DEFAULT 'member' COMMENT 'creator/member',
  `joined_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_trip_user` (`trip_id`, `user_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='行程成员表';

-- 行程候选景点表
CREATE TABLE IF NOT EXISTS `trip_item` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `trip_id` BIGINT NOT NULL COMMENT '行程ID',
  `attraction_id` BIGINT DEFAULT NULL COMMENT '景区ID',
  `name` VARCHAR(100) NOT NULL COMMENT '景点名称',
  `city` VARCHAR(50) DEFAULT NULL COMMENT '城市',
  `day` INT DEFAULT 1 COMMENT '第几天',
  `order_seq` INT DEFAULT 0 COMMENT '排序序号',
  `category` VARCHAR(50) DEFAULT 'attraction' COMMENT 'attraction/hotel/restaurant',
  `estimated_cost` DECIMAL(10,2) DEFAULT 0 COMMENT '预估费用',
  `proposed_by` VARCHAR(50) DEFAULT NULL COMMENT '提议人',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_trip` (`trip_id`),
  KEY `idx_trip_day` (`trip_id`, `day`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='行程候选项目表';

-- 投票表
CREATE TABLE IF NOT EXISTS `trip_vote` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `trip_id` BIGINT NOT NULL COMMENT '行程ID',
  `item_id` BIGINT NOT NULL COMMENT '行程项目ID',
  `user_name` VARCHAR(50) NOT NULL COMMENT '投票人',
  `vote_type` VARCHAR(10) DEFAULT 'up' COMMENT 'up/down',
  `comment` VARCHAR(200) DEFAULT NULL COMMENT '投票备注',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_vote` (`item_id`, `user_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='行程投票表';

-- 行程聊天表
CREATE TABLE IF NOT EXISTS `trip_chat` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `trip_id` BIGINT NOT NULL COMMENT '行程ID',
  `user_name` VARCHAR(50) NOT NULL COMMENT '发送人',
  `message` VARCHAR(500) NOT NULL COMMENT '消息内容',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_trip` (`trip_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='行程聊天表';
