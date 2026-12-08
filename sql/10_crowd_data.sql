-- ============================================
-- 10_crowd_data.sql — 景区实时人流量数据
-- ============================================
USE `wenlv_tourism`;

-- 人流量数据表
CREATE TABLE IF NOT EXISTS `crowd_data` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `attraction_id` BIGINT NOT NULL COMMENT '景区ID',
  `date` DATE NOT NULL COMMENT '日期',
  `hour` INT NOT NULL COMMENT '小时(0-23)',
  `crowd_count` INT NOT NULL DEFAULT 0 COMMENT '当前人数',
  `crowd_level` VARCHAR(10) DEFAULT 'low' COMMENT 'low/medium/high/peak',
  `capacity` INT DEFAULT 5000 COMMENT '景区容量上限',
  `is_holiday` TINYINT DEFAULT 0 COMMENT '是否节假日',
  `weather` VARCHAR(20) DEFAULT 'sunny' COMMENT '天气: sunny/cloudy/rainy/snowy',
  `temperature` DECIMAL(4,1) DEFAULT 20.0 COMMENT '温度',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_attr_date_hour` (`attraction_id`, `date`, `hour`),
  KEY `idx_attr_date` (`attraction_id`, `date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='景区人流量数据';

-- 人流量预测建议表
CREATE TABLE IF NOT EXISTS `crowd_forecast` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `attraction_id` BIGINT NOT NULL COMMENT '景区ID',
  `date` DATE NOT NULL COMMENT '日期',
  `best_hour_start` INT NOT NULL COMMENT '最佳游览开始时段',
  `best_hour_end` INT NOT NULL COMMENT '最佳游览结束时段',
  `expected_level` VARCHAR(10) COMMENT '预期拥挤度',
  `recommendation` VARCHAR(500) COMMENT '推荐建议',
  `confidence` DECIMAL(3,2) DEFAULT 0.80 COMMENT '置信度',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_attr_date` (`attraction_id`, `date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='人流量预测建议';

-- ============================================
-- 批量生成模拟人流量数据（基于景区热度和时间规律）
--
-- 说明：原实现用游标逐景区逐小时 INSERT，1.4 万个景区 × 7 天 × 11 小时
--       ≈ 110 万行，实测要跑 2 小时，一键部署会卡死在这一步。
--       这里改为集合式 INSERT ... SELECT，同样的算法，约 1 分钟完成；
--       已存在数据的景区自动跳过（可重复执行）。
-- 规则：基础人数 = (10 + min(heat,15000)/200) × 时段系数 × 周末 1.5，再按人数划拥挤度
--       热度已按 5A 4500~15000 / 4A 900~7000 / 3A 150~3000 的尺度补齐（见 sql/16），
--       原先 min(heat,100) 会让所有热度≥100 的景区口径完全相同，这里改为线性缩放。
-- ============================================
DELIMITER $$
DROP PROCEDURE IF EXISTS `sp_fill_crowd_data`$$
CREATE PROCEDURE `sp_fill_crowd_data`()
BEGIN
  INSERT IGNORE INTO crowd_data
    (attraction_id, date, hour, crowd_count, crowd_level, capacity, is_holiday, weather, temperature)
  SELECT
    t.aid, t.dt, t.hr, t.cnt,
    CASE WHEN t.cnt < 3000 THEN 'low'
         WHEN t.cnt < 6000 THEN 'medium'
         WHEN t.cnt < 9000 THEN 'high'
         ELSE 'peak' END,
    10000, t.hol,
    CASE WHEN RAND() < 0.7 THEN 'sunny'
         WHEN RAND() < 0.5 THEN 'cloudy'
         ELSE 'rainy' END,
    ROUND(15 + RAND() * 15, 1)
  FROM (
    SELECT
      a.id AS aid,
      d.dt AS dt,
      h.hr AS hr,
      CEIL( (10 + LEAST(COALESCE(a.heat, 0), 15000) / 200) *
        CASE WHEN h.hr BETWEEN 10 AND 14 THEN (80 + FLOOR(RAND() * 40))
             WHEN h.hr BETWEEN 8 AND 9   THEN (30 + FLOOR(RAND() * 30))
             ELSE (50 + FLOOR(RAND() * 30)) END
        * IF(DAYOFWEEK(d.dt) IN (1, 7), 1.5, 1) ) AS cnt,
      IF(DAYOFWEEK(d.dt) IN (1, 7), 1, 0) AS hol
    FROM attraction a
    CROSS JOIN (
      SELECT DATE_SUB(CURDATE(), INTERVAL n.d DAY) AS dt
      FROM (SELECT 0 AS d UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3
            UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6) n
    ) d
    CROSS JOIN (
      SELECT 8 AS hr  UNION ALL SELECT 9  UNION ALL SELECT 10 UNION ALL SELECT 11
      UNION ALL SELECT 12 UNION ALL SELECT 13 UNION ALL SELECT 14 UNION ALL SELECT 15
      UNION ALL SELECT 16 UNION ALL SELECT 17 UNION ALL SELECT 18
    ) h
    WHERE a.deleted = 0 AND a.status = 1
      AND NOT EXISTS (
        SELECT 1 FROM (SELECT DISTINCT attraction_id FROM crowd_data) c
        WHERE c.attraction_id = a.id
      )
  ) t;
END$$
DELIMITER ;

CALL sp_fill_crowd_data();

-- 生成预测建议（只为还没有建议的景区补，可重复执行）
INSERT IGNORE INTO crowd_forecast
  (attraction_id, date, best_hour_start, best_hour_end, expected_level, recommendation, confidence)
SELECT a.id, CURDATE(),
  CASE WHEN a.heat >= 6000 THEN 8 ELSE 9 END,
  CASE WHEN a.heat >= 6000 THEN 10 ELSE 11 END,
  CASE WHEN a.heat >= 6000 THEN 'medium' ELSE 'low' END,
  CASE WHEN a.heat >= 6000
       THEN '建议在上午8:00-10:00到达，避开10:00-14:00高峰时段，预计游览2-3小时'
       ELSE '全天人流适中，建议上午游览体验更佳，预计游览2-3小时' END,
  0.85
FROM attraction a
WHERE a.deleted = 0 AND a.status = 1
  AND NOT EXISTS (
    SELECT 1 FROM (SELECT DISTINCT attraction_id FROM crowd_forecast) f
    WHERE f.attraction_id = a.id
  );
