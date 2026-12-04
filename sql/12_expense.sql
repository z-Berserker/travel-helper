-- ============================================
-- 12_expense.sql — 旅游消费账单
-- ============================================
USE `wenlv_tourism`;

-- 消费记录表
CREATE TABLE IF NOT EXISTS `expense` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `trip_id` BIGINT DEFAULT NULL COMMENT '关联行程ID',
  `title` VARCHAR(200) NOT NULL COMMENT '消费标题',
  `category` VARCHAR(50) NOT NULL DEFAULT 'other' COMMENT 'ticket/hotel/food/transport/shopping/other',
  `amount` DECIMAL(10,2) NOT NULL COMMENT '金额',
  `currency` VARCHAR(10) DEFAULT 'CNY' COMMENT '币种',
  `pay_date` DATE NOT NULL COMMENT '消费日期',
  `payer` VARCHAR(50) NOT NULL COMMENT '付款人',
  `participants` VARCHAR(500) DEFAULT NULL COMMENT '参与人(逗号分隔)',
  `split_type` VARCHAR(20) DEFAULT 'aa' COMMENT 'aa/equal/payer_only/custom',
  `note` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `city` VARCHAR(50) DEFAULT NULL COMMENT '消费城市',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_trip` (`trip_id`),
  KEY `idx_payer` (`payer`),
  KEY `idx_date` (`pay_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='旅游消费记录表';

-- 结算记录表
CREATE TABLE IF NOT EXISTS `expense_settlement` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `trip_id` BIGINT DEFAULT NULL COMMENT '行程ID',
  `from_user` VARCHAR(50) NOT NULL COMMENT '付款方',
  `to_user` VARCHAR(50) NOT NULL COMMENT '收款方',
  `amount` DECIMAL(10,2) NOT NULL COMMENT '结算金额',
  `status` VARCHAR(20) DEFAULT 'pending' COMMENT 'pending/settled',
  `settle_time` DATETIME DEFAULT NULL,
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_trip` (`trip_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='结算记录表';
