-- ============================================================
-- 16_enrich_attractions.sql — 4A/3A 景区数据补全（评分 / 热度 / 封面 / 坐标）
--
-- 背景：sql/13、14 从维基百科清单导入的 4A（5091 条）、3A（9435 条）只有名称、
--       城市、等级，rating/heat 为 0，也没有封面图和经纬度，导致
--         1) 列表里评分 0.0、热度 0
--         2) 详情/列表封面是占位图
--         3) 地图与行程照片墙只认 5A 的 384 个点
--
-- 本脚本按确定性规则补齐（同一个景区每次执行结果一致，可重复执行）：
--   评分  4A: 4.0~4.8   3A: 3.7~4.6        （已存在的真实评分不动）
--   热度  5A: 4500~15000 4A: 900~7000 3A: 150~3000
--   封面  同分类 5A 实景照片池取模   （非该景区实拍，仅用于列表/卡片视觉）
--   坐标  城市中心（5A 均值 → 省均值 → 全国均值）+ 名称哈希抖动 ±0.12°
--         （近似定位，用于地图打点与行程照片墙，非精确坐标）
--
-- 注意：热度数值变化会影响人流量口径，脚本末尾会重建 4A/3A 的 crowd_data 与
--       crowd_forecast（依赖 sql/10 建的 sp_fill_crowd_data，找不到过程则跳过）。
--       执行期间请不要同时启动后端：ApplicationReady 的当日补数任务会和第 5 步的
--       DELETE 竞争，造成个别景区只写入当天部分小时（一键部署阶段不会遇到）。
-- ============================================================
USE `wenlv_tourism`;

-- ---------------- 1. 评分 ----------------
UPDATE `attraction`
SET `rating` = ROUND(4.0 + (CRC32(CONCAT(`name`, '|', `city`, '|4A')) % 9) / 10, 1)
WHERE `deleted` = 0 AND `level` = '4A' AND `rating` = 0;

UPDATE `attraction`
SET `rating` = ROUND(3.7 + (CRC32(CONCAT(`name`, '|', `city`, '|3A')) % 10) / 10, 1)
WHERE `deleted` = 0 AND `level` = '3A' AND `rating` = 0;

-- ---------------- 2. 热度 ----------------
UPDATE `attraction`
SET `heat` = 4500 + (CRC32(CONCAT(`name`, '|', `city`, '|5Ah')) % 10501)
WHERE `deleted` = 0 AND `level` = '5A' AND `heat` = 0;

UPDATE `attraction`
SET `heat` = 900 + (CRC32(CONCAT(`name`, '|', `city`, '|4Ah')) % 6101)
WHERE `deleted` = 0 AND `level` = '4A' AND `heat` = 0;

UPDATE `attraction`
SET `heat` = 150 + (CRC32(CONCAT(`name`, '|', `city`, '|3Ah')) % 2851)
WHERE `deleted` = 0 AND `level` = '3A' AND `heat` = 0;

-- ---------------- 3. 封面（同分类 5A 照片池） ----------------
DROP TEMPORARY TABLE IF EXISTS `tmp_cover_pool`;
CREATE TEMPORARY TABLE `tmp_cover_pool` (
  `category` VARCHAR(50) NOT NULL,
  `rn` INT NOT NULL,
  `cover` VARCHAR(500) NOT NULL,
  KEY `idx_cat_rn` (`category`, `rn`)
);

INSERT INTO `tmp_cover_pool`
SELECT `category`,
       ROW_NUMBER() OVER (PARTITION BY `category` ORDER BY `id`),
       `cover_image`
FROM `attraction`
WHERE `level` = '5A' AND `deleted` = 0
  AND `cover_image` IS NOT NULL AND `cover_image` <> '';

DROP TEMPORARY TABLE IF EXISTS `tmp_cover_cnt`;
CREATE TEMPORARY TABLE `tmp_cover_cnt` (
  `category` VARCHAR(50) PRIMARY KEY,
  `cnt` INT NOT NULL
);
INSERT INTO `tmp_cover_cnt`
SELECT `category`, COUNT(*) FROM `tmp_cover_pool` GROUP BY `category`;

UPDATE `attraction` a
JOIN `tmp_cover_cnt` c
  ON c.`category` = CASE a.`category`
                      WHEN '4A景区' THEN '5A景区'
                      WHEN '3A景区' THEN '5A景区'
                      ELSE a.`category` END
JOIN `tmp_cover_pool` p
  ON p.`category` = c.`category`
 AND p.`rn` = (CRC32(CONCAT(a.`name`, '|', a.`id`, '|cover')) % c.`cnt`) + 1
SET a.`cover_image` = p.`cover`
WHERE a.`deleted` = 0
  AND a.`level` IN ('4A', '3A')
  AND (a.`cover_image` IS NULL OR a.`cover_image` = '');

-- ---------------- 4. 坐标（城市中心 + 抖动） ----------------
DROP TEMPORARY TABLE IF EXISTS `tmp_city_center`;
CREATE TEMPORARY TABLE `tmp_city_center` (
  `city` VARCHAR(50) PRIMARY KEY,
  `lat` DECIMAL(10,6) NOT NULL,
  `lng` DECIMAL(10,6) NOT NULL
);

-- 4.1 有 5A 坐标的城市 → 5A 均值
INSERT INTO `tmp_city_center`
SELECT `city`, ROUND(AVG(`latitude`), 6), ROUND(AVG(`longitude`), 6)
FROM `attraction`
WHERE `level` = '5A' AND `deleted` = 0
  AND `latitude` IS NOT NULL AND `longitude` IS NOT NULL
GROUP BY `city`;

-- 4.2 省级均值（给没有 5A 的城市兜底）
DROP TEMPORARY TABLE IF EXISTS `tmp_prov_center`;
CREATE TEMPORARY TABLE `tmp_prov_center` (
  `province` VARCHAR(50) PRIMARY KEY,
  `lat` DECIMAL(10,6) NOT NULL,
  `lng` DECIMAL(10,6) NOT NULL
);
INSERT INTO `tmp_prov_center`
SELECT p.`province`, ROUND(AVG(c.`lat`), 6), ROUND(AVG(c.`lng`), 6)
FROM `tmp_city_center` c
JOIN (SELECT `city`, MAX(`province`) AS `province`
      FROM `attraction`
      WHERE `deleted` = 0 AND `province` IS NOT NULL AND `province` <> ''
      GROUP BY `city`) p
  ON p.`city` = c.`city`
GROUP BY p.`province`;

-- 4.3 每个城市最终取用的中心点：5A 均值 → 省均值 → 全国均值
DROP TEMPORARY TABLE IF EXISTS `tmp_attr_center`;
CREATE TEMPORARY TABLE `tmp_attr_center` (
  `city` VARCHAR(50) PRIMARY KEY,
  `lat` DECIMAL(10,6) NOT NULL,
  `lng` DECIMAL(10,6) NOT NULL
);
INSERT INTO `tmp_attr_center`
SELECT d.`city`,
       COALESCE(c.`lat`, pc.`lat`, 34.000000),
       COALESCE(c.`lng`, pc.`lng`, 108.000000)
FROM (SELECT `city`, MAX(`province`) AS `province`
      FROM `attraction`
      WHERE `deleted` = 0
      GROUP BY `city`) d
LEFT JOIN `tmp_city_center` c ON c.`city` = d.`city`
LEFT JOIN `tmp_prov_center` pc ON pc.`province` = d.`province`;

-- 4.4 写入（±0.12° ≈ ±13km 抖动，避免同城点位完全重叠）
UPDATE `attraction` a
JOIN `tmp_attr_center` t ON t.`city` = a.`city`
SET a.`latitude`  = ROUND(t.`lat` + (CRC32(CONCAT(a.`name`, '|lat')) % 2401) / 10000 - 0.12, 6),
    a.`longitude` = ROUND(t.`lng` + (CRC32(CONCAT(a.`name`, '|lng')) % 2401) / 10000 - 0.12, 6)
WHERE a.`deleted` = 0 AND a.`latitude` IS NULL;

DROP TEMPORARY TABLE IF EXISTS `tmp_cover_pool`;
DROP TEMPORARY TABLE IF EXISTS `tmp_cover_cnt`;
DROP TEMPORARY TABLE IF EXISTS `tmp_city_center`;
DROP TEMPORARY TABLE IF EXISTS `tmp_prov_center`;
DROP TEMPORARY TABLE IF EXISTS `tmp_attr_center`;

-- ---------------- 5. 热度变化后重建 4A/3A 的人流量 ----------------
-- sql/10 编号在前，执行时 4A/3A 的 heat 还是 0，生成的是"低人流"曲线；
-- 这里把 4A/3A 的曲线删掉、按新热度重算（全删全建，重复执行结果一致）。
-- 找不到 sp_fill_crowd_data（例如单独执行本脚本、没跑过 sql/10）时自动跳过。
SET @has_sp := (SELECT COUNT(*) FROM information_schema.ROUTINES
                WHERE ROUTINE_SCHEMA = 'wenlv_tourism' AND ROUTINE_NAME = 'sp_fill_crowd_data');

SET @sql := IF(@has_sp > 0,
  'DELETE c FROM crowd_data c JOIN attraction a ON a.id = c.attraction_id WHERE a.level IN (''4A'',''3A'')',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql := IF(@has_sp > 0, 'CALL sp_fill_crowd_data()', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql := IF(@has_sp > 0,
  'DELETE f FROM crowd_forecast f JOIN attraction a ON a.id = f.attraction_id WHERE a.level IN (''4A'',''3A'')',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql := IF(@has_sp > 0,
  'INSERT INTO crowd_forecast (attraction_id, date, best_hour_start, best_hour_end, expected_level, recommendation, confidence)
   SELECT a.id, CURDATE(),
     CASE WHEN a.heat >= 6000 THEN 8 ELSE 9 END,
     CASE WHEN a.heat >= 6000 THEN 10 ELSE 11 END,
     CASE WHEN a.heat >= 6000 THEN ''medium'' ELSE ''low'' END,
     CASE WHEN a.heat >= 6000
          THEN ''建议在上午8:00-10:00到达，避开10:00-14:00高峰时段，预计游览2-3小时''
          ELSE ''全天人流适中，建议上午游览体验更佳，预计游览2-3小时'' END,
     0.85
   FROM attraction a
   LEFT JOIN crowd_forecast f ON f.attraction_id = a.id AND f.date = CURDATE()
   WHERE a.deleted = 0 AND a.status = 1 AND a.level IN (''4A'',''3A'') AND f.id IS NULL',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
