-- ============================================================
-- 18_ticket_price.sql  4A / 3A 门票参考价补齐
--
-- 背景：4A/3A 景区来自维基百科等级清单，没有票价，ticket_price 全为 0，
--      列表与详情页会显示 ￥0.00。本脚本按"等级 + 分类"给出参考价。
--
-- 口径（可见 docs/11_数据真实性与更新方案.md）：
--   参考价 = 该等级该分类的基准价 × (0.80 ~ 1.20 的确定性抖动)
--   抖动来自 CRC32(名称+id)，同一景区每次执行结果一致，不会随机漂移。
--   结果按 5 元取整，下限 20 元。
--
-- 幂等：只更新 level IN ('4A','3A') 且 ticket_price = 0 的记录，
--      已有真实票价（如广州塔 150）不动，5A 一律不动。
--
-- 注意：这是"参考价"，答辩时口径统一为"按等级与类型的估算票价"，
--      真实票价以景区公告 / OTA 当日价为准。
-- ============================================================
USE `wenlv_tourism`;

DROP TEMPORARY TABLE IF EXISTS `tmp_price_base`;
CREATE TEMPORARY TABLE `tmp_price_base` (
  `category` VARCHAR(32) NOT NULL COMMENT '景区分类',
  `p4`       DECIMAL(10,2) NOT NULL COMMENT '4A 基准价',
  `p3`       DECIMAL(10,2) NOT NULL COMMENT '3A 基准价',
  PRIMARY KEY (`category`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

INSERT INTO `tmp_price_base` (`category`, `p4`, `p3`) VALUES
  ('主题乐园', 200.00, 120.00),
  ('动物园',   150.00,  90.00),
  ('演艺',     220.00, 130.00),
  ('自然',     110.00,  60.00),
  ('人文',      80.00,  45.00),
  ('4A景区',    95.00,  55.00),
  ('3A景区',    70.00,  45.00),
  ('5A景区',   100.00,  60.00),
  ('综合',      90.00,  50.00);

UPDATE `attraction` a
JOIN `tmp_price_base` b
  ON b.`category` = COALESCE(NULLIF(a.`category`, ''), '综合')
SET a.`ticket_price` = GREATEST(20, ROUND(
      (CASE WHEN a.`level` = '4A' THEN b.`p4` ELSE b.`p3` END)
      * (0.80 + (CRC32(CONCAT(a.`name`, '|', a.`id`)) % 41) / 100)
      / 5) * 5)
WHERE a.`level` IN ('4A', '3A')
  AND a.`deleted` = 0
  AND (a.`ticket_price` IS NULL OR a.`ticket_price` = 0);

DROP TEMPORARY TABLE IF EXISTS `tmp_price_base`;

-- ---------- 校验 ----------
SELECT `level`,
       COUNT(*)                        AS cnt,
       SUM(`ticket_price` > 0)         AS priced,
       MIN(NULLIF(`ticket_price`, 0))  AS min_price,
       ROUND(AVG(NULLIF(`ticket_price`, 0))) AS avg_price,
       MAX(`ticket_price`)             AS max_price
FROM `attraction`
WHERE `deleted` = 0
GROUP BY `level`
ORDER BY `level`;
