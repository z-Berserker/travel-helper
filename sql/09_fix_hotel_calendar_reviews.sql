-- ============================================================
-- 修复：07_real_hotels.sql 用 TRUNCATE 重建酒店后，
-- 04_hotel_enhance.sql 生成的价格日历 / 评论变成孤儿数据，
-- 导致新版真实酒店详情页「价格日历」「用户评论」空白。
-- 本脚本幂等，可重复执行；执行后无需改代码即可看到数据。
-- ============================================================

USE `wenlv_tourism`;

-- ---------- 1. 清理孤儿数据 ----------
DELETE FROM `hotel_price_calendar` WHERE `hotel_id` NOT IN (SELECT `id` FROM `hotel` WHERE `deleted` = 0);
DELETE FROM `hotel_review`        WHERE `hotel_id` NOT IN (SELECT `id` FROM `hotel` WHERE `deleted` = 0);

-- ---------- 2. 为所有酒店生成未来 30 天价格日历（周末 +20%） ----------
DROP PROCEDURE IF EXISTS `sp_refill_price_calendar`;
DELIMITER $$
CREATE PROCEDURE `sp_refill_price_calendar`()
BEGIN
  DECLARE i INT DEFAULT 0;
  DECLARE d DATE;
  DECLARE dow INT;
  DECLARE hid BIGINT;
  DECLARE base_price DECIMAL(10,2);
  DECLARE done INT DEFAULT 0;
  DECLARE cur CURSOR FOR SELECT `id`, `price` FROM `hotel` WHERE `deleted` = 0;
  DECLARE CONTINUE HANDLER FOR NOT FOUND SET done = 1;

  OPEN cur;
  read_loop: LOOP
    FETCH cur INTO hid, base_price;
    IF done = 1 THEN LEAVE read_loop; END IF;
    IF base_price IS NULL OR base_price <= 0 THEN SET base_price = 288.00; END IF;
    SET i = 0;
    WHILE i < 30 DO
      SET d = DATE_ADD(CURDATE(), INTERVAL i DAY);
      SET dow = DAYOFWEEK(d);
      INSERT INTO `hotel_price_calendar` (`hotel_id`, `price_date`, `price`, `stock`, `is_weekend`)
      SELECT hid, d,
        CASE WHEN dow IN (1, 7) THEN ROUND(base_price * 1.2, 2) ELSE base_price END,
        FLOOR(5 + RAND() * 10),
        CASE WHEN dow IN (1, 7) THEN 1 ELSE 0 END
      WHERE NOT EXISTS (SELECT 1 FROM `hotel_price_calendar` p WHERE p.`hotel_id` = hid AND p.`price_date` = d);
      SET i = i + 1;
    END WHILE;
  END LOOP;
  CLOSE cur;
END$$
DELIMITER ;
CALL sp_refill_price_calendar();
DROP PROCEDURE IF EXISTS `sp_refill_price_calendar`;

-- ---------- 3. 为尚无评论的酒店生成 3 条示例评论 ----------
INSERT INTO `hotel_review` (`hotel_id`, `user_name`, `rating`, `content`, `create_time`)
SELECT h.`id`, t.`user_name`, t.`rating`, t.`content`, NOW() - INTERVAL t.`idx` DAY
FROM `hotel` h
CROSS JOIN (
  SELECT 0 AS idx, '旅行达人' AS user_name, 4.8 AS rating, '位置不错，出行方便，房间干净整洁，服务也挺到位，下次还会考虑。' AS content
  UNION ALL SELECT 1, '匿名用户', 4.6, '性价比很高，设施齐全，前台办理入住很快，整体体验超出预期。'
  UNION ALL SELECT 2, '商务出行', 4.7, '交通方便，周边吃饭购物都便利，隔音比想象中好，推荐。'
) t
WHERE h.`deleted` = 0
  AND NOT EXISTS (SELECT 1 FROM `hotel_review` r WHERE r.`hotel_id` = h.`id`);

-- ---------- 4. 回填评论数 ----------
UPDATE `hotel` h SET h.`comment_count` = (SELECT COUNT(*) FROM `hotel_review` r WHERE r.`hotel_id` = h.`id`);

-- ---------- 5. 验证 ----------
SELECT 'hotel' AS t, COUNT(*) AS cnt FROM `hotel` WHERE `deleted` = 0
UNION ALL SELECT 'price_calendar', COUNT(*) FROM `hotel_price_calendar`
UNION ALL SELECT 'review', COUNT(*) FROM `hotel_review`;
