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

-- 批量生成模拟人流量数据（基于景区热度和时间规律）
DELIMITER $$
DROP PROCEDURE IF EXISTS `sp_fill_crowd_data`$$
CREATE PROCEDURE `sp_fill_crowd_data`()
BEGIN
  DECLARE done INT DEFAULT 0;
  DECLARE v_id BIGINT;
  DECLARE v_heat INT;
  DECLARE v_date DATE;
  DECLARE v_hour INT;
  DECLARE v_base INT;
  DECLARE v_count INT;
  DECLARE v_level VARCHAR(10);
  DECLARE v_dow INT;
  DECLARE v_is_holiday TINYINT;
  DECLARE cur CURSOR FOR SELECT id, heat FROM attraction WHERE deleted=0 AND status=1 AND heat IS NOT NULL;
  DECLARE CONTINUE HANDLER FOR NOT FOUND SET done = 1;
  
  OPEN cur;
  read_loop: LOOP
    FETCH cur INTO v_id, v_heat;
    IF done = 1 THEN LEAVE read_loop; END IF;
    
    -- 生成最近7天数据
    SET v_date = DATE_SUB(CURDATE(), INTERVAL 6 DAY);
    WHILE v_date <= CURDATE() DO
      SET v_dow = DAYOFWEEK(v_date);
      SET v_is_holiday = CASE WHEN v_dow IN (1,7) THEN 1 ELSE 0 END;
      
      SET v_hour = 8;
      WHILE v_hour <= 18 DO
        -- 基础人数 = 热度 * 时段系数 * 日期系数
        SET v_base = LEAST(v_heat, 100);
        
        -- 时段系数: 8-10点上升, 10-14点高峰, 14-18点下降
        IF v_hour BETWEEN 10 AND 14 THEN
          SET v_count = v_base * (80 + FLOOR(RAND()*40));
        ELSEIF v_hour BETWEEN 8 AND 9 THEN
          SET v_count = v_base * (30 + FLOOR(RAND()*30));
        ELSE
          SET v_count = v_base * (50 + FLOOR(RAND()*30));
        END IF;
        
        -- 周末加成
        IF v_is_holiday = 1 THEN
          SET v_count = CEIL(v_count * 1.5);
        END IF;
        
        -- 拥挤度等级
        IF v_count < 3000 THEN SET v_level = 'low';
        ELSEIF v_count < 6000 THEN SET v_level = 'medium';
        ELSEIF v_count < 9000 THEN SET v_level = 'high';
        ELSE SET v_level = 'peak';
        END IF;
        
        INSERT IGNORE INTO crowd_data (attraction_id, date, hour, crowd_count, crowd_level, capacity, is_holiday, weather, temperature)
        VALUES (v_id, v_date, v_hour, v_count, v_level, 10000, v_is_holiday, 
          CASE WHEN RAND()<0.7 THEN 'sunny' WHEN RAND()<0.5 THEN 'cloudy' ELSE 'rainy' END,
          ROUND(15 + RAND()*15, 1));
        
        SET v_hour = v_hour + 1;
      END WHILE;
      SET v_date = DATE_ADD(v_date, INTERVAL 1 DAY);
    END WHILE;
  END LOOP;
  CLOSE cur;
END$$
DELIMITER ;

CALL sp_fill_crowd_data();

-- 生成预测建议
INSERT IGNORE INTO crowd_forecast (attraction_id, date, best_hour_start, best_hour_end, expected_level, recommendation, confidence)
SELECT a.id, CURDATE(), 
  CASE WHEN a.heat > 80 THEN 8 ELSE 9 END,
  CASE WHEN a.heat > 80 THEN 10 ELSE 11 END,
  CASE WHEN a.heat > 80 THEN 'medium' ELSE 'low' END,
  CASE 
    WHEN a.heat > 80 THEN CONCAT('建议在上午', '8:00-10:00', '到达，避开10:00-14:00高峰时段，预计游览2-3小时')
    ELSE CONCAT('全天人流适中，建议上午游览体验更佳，预计游览', '2-3', '小时')
  END,
  0.85
FROM attraction a WHERE a.deleted=0 AND a.status=1;
