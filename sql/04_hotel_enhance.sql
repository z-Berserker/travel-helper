-- ============================================================
-- 酒店增强：设施字段 + 价格日历表 + 评论表 + 封面图 + 种子数据
-- 依赖 03_hotel_extend.sql 已执行
-- ============================================================

USE `wenlv_tourism`;

-- ---------- 1. hotel 表再加字段 ----------
SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS
             WHERE TABLE_SCHEMA='wenlv_tourism' AND TABLE_NAME='hotel' AND COLUMN_NAME='facilities');
SET @sql := IF(@col=0, 'ALTER TABLE `hotel` ADD COLUMN `facilities` VARCHAR(500) DEFAULT NULL COMMENT ''设施，逗号分隔'' AFTER `tags`', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS
             WHERE TABLE_SCHEMA='wenlv_tourism' AND TABLE_NAME='hotel' AND COLUMN_NAME='lat');
SET @sql := IF(@col=0, 'ALTER TABLE `hotel` ADD COLUMN `lat` DECIMAL(10,6) DEFAULT NULL COMMENT ''纬度'' AFTER `facilities`', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS
             WHERE TABLE_SCHEMA='wenlv_tourism' AND TABLE_NAME='hotel' AND COLUMN_NAME='lng');
SET @sql := IF(@col=0, 'ALTER TABLE `hotel` ADD COLUMN `lng` DECIMAL(10,6) DEFAULT NULL COMMENT ''经度'' AFTER `lat`', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS
             WHERE TABLE_SCHEMA='wenlv_tourism' AND TABLE_NAME='hotel' AND COLUMN_NAME='comment_count');
SET @sql := IF(@col=0, 'ALTER TABLE `hotel` ADD COLUMN `comment_count` INT DEFAULT 0 COMMENT ''评论数'' AFTER `lng`', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ---------- 2. 价格日历表 ----------
CREATE TABLE IF NOT EXISTS `hotel_price_calendar` (
  `id`        BIGINT NOT NULL AUTO_INCREMENT,
  `hotel_id`  BIGINT NOT NULL COMMENT '酒店ID',
  `price_date` DATE NOT NULL COMMENT '日期',
  `price`     DECIMAL(10,2) NOT NULL COMMENT '当日价格',
  `stock`     INT DEFAULT 10 COMMENT '剩余房量',
  `is_weekend` TINYINT DEFAULT 0 COMMENT '是否周末',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_hotel_date` (`hotel_id`, `price_date`),
  KEY `idx_date` (`price_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='酒店价格日历';

-- ---------- 3. 评论表 ----------
CREATE TABLE IF NOT EXISTS `hotel_review` (
  `id`         BIGINT NOT NULL AUTO_INCREMENT,
  `hotel_id`   BIGINT NOT NULL COMMENT '酒店ID',
  `user_name`  VARCHAR(50) NOT NULL COMMENT '评论人',
  `rating`     DECIMAL(2,1) DEFAULT 5.0 COMMENT '评分',
  `content`    VARCHAR(500) NOT NULL COMMENT '评论内容',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_hotel` (`hotel_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='酒店评论';

-- ---------- 4. 更新现有酒店封面图 + 设施 + 坐标 ----------
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel1/400/250', `facilities`='WiFi,停车场,泳池,健身房,餐厅', `lat`=23.0033, `lng`=113.3275, `comment_count`=86 WHERE `name`='长隆酒店(广州)';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel2/400/250', `facilities`='WiFi,停车场,泳池,餐厅', `lat`=23.0050, `lng`=113.3300, `comment_count`=64 WHERE `name`='广州番禺万豪度假酒店';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel3/400/250', `facilities`='WiFi,停车场,亲子乐园,餐厅', `lat`=23.0035, `lng`=113.3280, `comment_count`=92 WHERE `name`='广州长隆熊猫酒店';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel4/400/250', `facilities`='WiFi,停车场,餐厅', `lat`=23.0120, `lng`=113.3500, `comment_count`=53 WHERE `name`='广州番禺希尔顿欢朋酒店';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel5/400/250', `facilities`='WiFi,停车场', `lat`=23.0200, `lng`=113.3600, `comment_count`=128 WHERE `name`='广州维也纳国际酒店(长隆店)';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel6/400/250', `facilities`='WiFi,停车场,泳池,健身房,餐厅,SPA', `lat`=31.2397, `lng`=121.4908, `comment_count`=71 WHERE `name`='上海外滩茂悦大酒店';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel7/400/250', `facilities`='WiFi,停车场,泳池,亲子乐园,餐厅', `lat`=31.1434, `lng`=121.6570, `comment_count`=58 WHERE `name`='上海迪士尼乐园酒店';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel8/400/250', `facilities`='WiFi,餐厅', `lat`=31.2345, `lng`=121.4767, `comment_count`=89 WHERE `name`='上海锦江都城经典(南京路店)';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel9/400/250', `facilities`='WiFi,停车场,餐厅', `lat`=39.9143, `lng`=116.4174, `comment_count`=67 WHERE `name`='北京故宫角楼智选假日酒店';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel10/400/250', `facilities`='WiFi,停车场,餐厅', `lat`=39.9087, `lng`=116.4633, `comment_count`=45 WHERE `name`='北京前门建国饭店';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel11/400/250', `facilities`='WiFi,停车场,茶室', `lat`=39.9375, `lng`=116.4032, `comment_count`=38 WHERE `name`='北京胡同里四合院酒店';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel12/400/250', `facilities`='WiFi,停车场,泳池,餐厅,SPA', `lat`=30.2400, `lng`=120.1380, `comment_count`=52 WHERE `name`='杭州西湖国宾馆';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel13/400/250', `facilities`='WiFi,停车场,泳池,SPA,餐厅', `lat`=30.2700, `lng`=120.0800, `comment_count`=34 WHERE `name`='杭州西溪悦榕庄';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel14/400/250', `facilities`='WiFi', `lat`=30.2300, `lng`=120.1500, `comment_count`=96 WHERE `name`='杭州如家精选(西湖店)';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel15/400/250', `facilities`='WiFi,停车场,健身房,餐厅,SPA', `lat`=30.6530, `lng`=104.0820, `comment_count`=43 WHERE `name`='成都太古里博舍酒店';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel16/400/250', `facilities`='WiFi,停车场,餐厅', `lat`=30.6570, `lng`=104.0810, `comment_count`=78 WHERE `name`='成都春熙路亚朵S酒店';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel17/400/250', `facilities`='WiFi,停车场,餐厅', `lat`=30.7300, `lng`=104.1500, `comment_count`=56 WHERE `name`='成都熊猫基地亚朵酒店';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel18/400/250', `facilities`='WiFi,停车场,泳池,水世界,餐厅', `lat`=18.3760, `lng`=109.7480, `comment_count`=61 WHERE `name`='三亚亚特兰蒂斯酒店';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel19/400/250', `facilities`='WiFi,停车场,泳池,餐厅', `lat`=18.3800, `lng`=109.7500, `comment_count`=47 WHERE `name`='三亚海棠湾天房洲际度假酒店';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel20/400/250', `facilities`='WiFi,停车场,泳池,餐厅', `lat`=18.2500, `lng`=109.5000, `comment_count`=83 WHERE `name`='三亚湾红树林度假世界';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel21/400/250', `facilities`='WiFi,停车场,餐厅', `lat`=34.2650, `lng`=108.9400, `comment_count`=65 WHERE `name`='西安钟楼亚朵S酒店';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel22/400/250', `facilities`='WiFi,停车场,餐厅', `lat`=34.2230, `lng`=108.9600, `comment_count`=52 WHERE `name`='西安大雁塔假日酒店';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel23/400/250', `facilities`='WiFi,停车场,茶室,餐厅', `lat`=26.8720, `lng`=100.2260, `comment_count`=41 WHERE `name`='丽江古城英迪格酒店';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel24/400/250', `facilities`='WiFi,停车场,SPA,餐厅', `lat`=26.9000, `lng`=100.1800, `comment_count`=28 WHERE `name`='丽江束河悦榕庄';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel25/400/250', `facilities`='WiFi', `lat`=26.8700, `lng`=100.2300, `comment_count`=73 WHERE `name`='丽江古城客栈(纳西人家)';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel26/400/250', `facilities`='WiFi,停车场,餐厅', `lat`=24.4480, `lng`=118.0700, `comment_count`=49 WHERE `name`='厦门鼓浪屿海上花园酒店';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel27/400/250', `facilities`='WiFi', `lat`=24.4400, `lng`=118.1100, `comment_count`=62 WHERE `name`='厦门曾厝垵文创村客栈';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel28/400/250', `facilities`='WiFi,停车场,餐厅', `lat`=24.7800, `lng`=110.4900, `comment_count`=55 WHERE `name`='桂林阳朔西街酒店';
UPDATE `hotel` SET `cover_image`='https://picsum.photos/seed/hotel29/400/250', `facilities`='WiFi,停车场,泳池,餐厅', `lat`=25.2700, `lng`=110.2900, `comment_count`=38 WHERE `name`='桂林漓江大瀑布饭店';

-- ---------- 5. 价格日历种子（未来30天，周末+20%） ----------
-- 用存储过程批量生成
DROP PROCEDURE IF EXISTS `sp_fill_price_calendar`;
DELIMITER $$
CREATE PROCEDURE `sp_fill_price_calendar`()
BEGIN
  DECLARE i INT DEFAULT 0;
  DECLARE d DATE;
  DECLARE dow INT;
  DECLARE hid BIGINT;
  DECLARE base_price DECIMAL(10,2);
  DECLARE done INT DEFAULT 0;
  DECLARE cur CURSOR FOR SELECT id, price FROM hotel WHERE deleted=0;
  DECLARE CONTINUE HANDLER FOR NOT FOUND SET done = 1;
  
  OPEN cur;
  read_loop: LOOP
    FETCH cur INTO hid, base_price;
    IF done = 1 THEN LEAVE read_loop; END IF;
    SET i = 0;
    WHILE i < 30 DO
      SET d = DATE_ADD(CURDATE(), INTERVAL i DAY);
      SET dow = DAYOFWEEK(d);
      INSERT INTO hotel_price_calendar (hotel_id, price_date, price, stock, is_weekend)
      SELECT hid, d,
        CASE WHEN dow IN (1, 7) THEN ROUND(base_price * 1.2, 2) ELSE base_price END,
        FLOOR(5 + RAND() * 10),
        CASE WHEN dow IN (1, 7) THEN 1 ELSE 0 END
      WHERE NOT EXISTS (SELECT 1 FROM hotel_price_calendar WHERE hotel_id=hid AND price_date=d);
      SET i = i + 1;
    END WHILE;
  END LOOP;
  CLOSE cur;
END$$
DELIMITER ;
CALL sp_fill_price_calendar();
DROP PROCEDURE IF EXISTS `sp_fill_price_calendar`;

-- ---------- 6. 评论种子 ----------
INSERT INTO `hotel_review` (`hotel_id`,`user_name`,`rating`,`content`)
SELECT h.id, r.user_name, r.rating, r.content
FROM `hotel` h
JOIN (
  SELECT '长隆酒店(广州)' AS n, '旅行家小王' AS user_name, 4.8 AS rating, '紧邻长隆乐园，带娃首选，含双早很方便' AS content
  UNION ALL SELECT '长隆酒店(广州)','美食达人',4.7,'自助餐品种丰富，泳池干净，会再来'
  UNION ALL SELECT '长隆酒店(广州)','匿名用户',4.9,'无限次入园太值了，服务态度好'
  UNION ALL SELECT '广州长隆熊猫酒店','宝妈联盟',4.6,'熊猫主题孩子超爱，大马戏门票含了很划算'
  UNION ALL SELECT '上海外滩茂悦大酒店','商务客',4.9,'外滩江景无敌，位置绝佳'
  UNION ALL SELECT '上海迪士尼乐园酒店','迪士尼粉',4.8,'提前入园特权太重要了，减少排队'
  UNION ALL SELECT '北京故宫角楼智选假日酒店','历史迷',4.7,'步行5分钟到故宫，性价比高'
  UNION ALL SELECT '杭州西湖国宾馆','度假客',4.9,'西湖边国宾馆，环境一流'
  UNION ALL SELECT '三亚亚特兰蒂斯酒店','亲子游',4.9,'水世界孩子玩疯了，含早餐值'
  UNION ALL SELECT '丽江古城英迪格酒店','文艺青年',4.8,'纳西庭院很有味道，古城里很方便'
  UNION ALL SELECT '广州番禺万豪度假酒店','度假家庭',4.7,'泳池很棒，距长隆近'
  UNION ALL SELECT '成都太古里博舍酒店','时尚达人',4.8,'设计型酒店，太古里购物方便'
  UNION ALL SELECT '三亚海棠湾天房洲际度假酒店','蜜月旅行',4.8,'海景房视野好，服务贴心'
  UNION ALL SELECT '西安钟楼亚朵S酒店','背包客',4.6,'钟楼地铁旁，去哪都方便'
  UNION ALL SELECT '厦门鼓浪屿海上花园酒店','海岛控',4.7,'鼓浪屿岛上，海景房很棒'
) r ON h.name = r.n
WHERE NOT EXISTS (SELECT 1 FROM hotel_review hr WHERE hr.hotel_id=h.id AND hr.user_name=r.user_name);

-- 更新酒店评论数
UPDATE hotel h SET h.comment_count = (SELECT COUNT(*) FROM hotel_review hr WHERE hr.hotel_id = h.id);

-- ---------- 7. 验证 ----------
SELECT 'hotel' AS t, COUNT(*) AS cnt FROM hotel WHERE deleted=0
UNION ALL SELECT 'price_calendar', COUNT(*) FROM hotel_price_calendar
UNION ALL SELECT 'review', COUNT(*) FROM hotel_review;
