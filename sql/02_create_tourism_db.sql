-- ============================================================
-- 文旅景区数据库（连接名：文旅景区数据）
-- 物理库名：wenlv_tourism
-- 说明：本脚本幂等，可重复执行
-- ============================================================
CREATE DATABASE IF NOT EXISTS `wenlv_tourism`
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;

USE `wenlv_tourism`;

CREATE TABLE IF NOT EXISTS `attraction` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` VARCHAR(100) NOT NULL COMMENT '景区名称',
  `city` VARCHAR(50) NOT NULL COMMENT '所在城市',
  `level` VARCHAR(20) DEFAULT NULL COMMENT '等级：5A/4A/3A',
  `category` VARCHAR(50) DEFAULT NULL COMMENT '分类：自然/人文/主题乐园',
  `description` TEXT COMMENT '简介',
  `open_time` VARCHAR(100) DEFAULT NULL COMMENT '开放时间',
  `ticket_price` DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '门票价格',
  `latitude` DECIMAL(10,6) DEFAULT NULL COMMENT '纬度',
  `longitude` DECIMAL(10,6) DEFAULT NULL COMMENT '经度',
  `cover_image` VARCHAR(500) DEFAULT NULL COMMENT '封面图',
  `address` VARCHAR(255) DEFAULT NULL COMMENT '地址',
  `rating` DECIMAL(3,1) NOT NULL DEFAULT 5.0 COMMENT '评分',
  `heat` INT NOT NULL DEFAULT 0 COMMENT '热度值',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 上架 0 下架',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_name_city` (`name`, `city`),
  KEY `idx_city` (`city`),
  KEY `idx_level` (`level`),
  KEY `idx_heat` (`heat`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='景区表';

CREATE TABLE IF NOT EXISTS `attraction_image` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `attraction_id` BIGINT NOT NULL COMMENT '景区 ID',
  `image_url` VARCHAR(500) NOT NULL COMMENT '图片 URL',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_attraction` (`attraction_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='景区图片表';

CREATE TABLE IF NOT EXISTS `scenic_route` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `attraction_id` BIGINT NOT NULL COMMENT '景区 ID',
  `name` VARCHAR(100) NOT NULL COMMENT '路线名称',
  `duration` VARCHAR(50) DEFAULT NULL COMMENT '建议时长',
  `distance_km` DECIMAL(8,2) DEFAULT NULL COMMENT '里程（公里）',
  `route_points` TEXT COMMENT '路线点位（JSON 或文本）',
  `description` TEXT COMMENT '路线说明',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_attraction` (`attraction_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='景区路线表';

CREATE TABLE IF NOT EXISTS `ticket_type` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `attraction_id` BIGINT NOT NULL COMMENT '景区 ID',
  `name` VARCHAR(100) NOT NULL COMMENT '票种名称',
  `price` DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '价格',
  `stock` INT NOT NULL DEFAULT 0 COMMENT '库存',
  `valid_days` INT NOT NULL DEFAULT 1 COMMENT '有效天数',
  `description` VARCHAR(255) DEFAULT NULL COMMENT '说明',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_attraction` (`attraction_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='票种表（预留）';

CREATE TABLE IF NOT EXISTS `hotel` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` VARCHAR(100) NOT NULL COMMENT '酒店名称',
  `city` VARCHAR(50) DEFAULT NULL COMMENT '城市',
  `address` VARCHAR(255) DEFAULT NULL COMMENT '地址',
  `star` INT DEFAULT NULL COMMENT '星级',
  `price` DECIMAL(10,2) DEFAULT 0.00 COMMENT '参考价',
  `cover_image` VARCHAR(500) DEFAULT NULL COMMENT '封面图',
  `description` TEXT COMMENT '简介',
  `phone` VARCHAR(30) DEFAULT NULL COMMENT '电话',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_city` (`city`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='酒店民宿表（预留）';

CREATE TABLE IF NOT EXISTS `restaurant` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` VARCHAR(100) NOT NULL COMMENT '餐厅名称',
  `city` VARCHAR(50) DEFAULT NULL COMMENT '城市',
  `address` VARCHAR(255) DEFAULT NULL COMMENT '地址',
  `cuisine` VARCHAR(50) DEFAULT NULL COMMENT '菜系',
  `avg_price` DECIMAL(10,2) DEFAULT 0.00 COMMENT '人均价格',
  `cover_image` VARCHAR(500) DEFAULT NULL COMMENT '封面图',
  `description` TEXT COMMENT '简介',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_city` (`city`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='餐厅表（预留）';

CREATE TABLE IF NOT EXISTS `guide_article` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `title` VARCHAR(200) NOT NULL COMMENT '标题',
  `attraction_id` BIGINT DEFAULT NULL COMMENT '关联景区 ID',
  `author` VARCHAR(50) DEFAULT NULL COMMENT '作者',
  `cover_image` VARCHAR(500) DEFAULT NULL COMMENT '封面图',
  `content` LONGTEXT COMMENT '正文',
  `view_count` INT NOT NULL DEFAULT 0 COMMENT '浏览量',
  `like_count` INT NOT NULL DEFAULT 0 COMMENT '点赞数',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 发布 0 草稿',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_attraction` (`attraction_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='攻略表（预留）';

CREATE TABLE IF NOT EXISTS `ai_session` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` BIGINT NOT NULL COMMENT '用户 ID',
  `title` VARCHAR(200) DEFAULT NULL COMMENT '会话标题',
  `model` VARCHAR(100) DEFAULT NULL COMMENT '使用的模型',
  `message_count` INT NOT NULL DEFAULT 0 COMMENT '消息数量',
  `last_message_time` DATETIME DEFAULT NULL COMMENT '最后消息时间',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI 会话表';

CREATE TABLE IF NOT EXISTS `ai_message` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `session_id` BIGINT NOT NULL COMMENT '会话 ID',
  `role` VARCHAR(20) NOT NULL COMMENT 'system/user/assistant',
  `content` TEXT COMMENT '消息内容',
  `tokens` INT DEFAULT NULL COMMENT 'Token 数',
  `model` VARCHAR(100) DEFAULT NULL COMMENT '模型',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_session` (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI 消息表';