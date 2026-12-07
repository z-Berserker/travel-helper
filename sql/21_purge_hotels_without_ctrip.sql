-- ============================================================
-- 21_purge_hotels_without_ctrip.sql
-- 删除（软删）在携程上查不到对应门店的酒店，保证列表里每一家点"携程预订"
-- 都能直达该酒店的携程详情页，不再出现"跳过去是别的城市默认列表"的情况。
--
-- 背景：
--   * 07 号脚本的 255 家 + 17 号脚本新增的 2360 家，共 2615 家来自高德 POI 快照；
--   * 19 号脚本用携程公开联想接口 + 坐标距离 + 名称相似度 + 详情页标题二次校验，
--     为 2008 家反查到了真实 hotelId；
--   * 剩下 607 家（多为中小旅馆/公寓/民宿，携程未收录或只收录了同名异地分店）
--     没有任何可信的详情页可达，之前的"携程搜索页兜底"实测关键词不生效
--     （打开后固定是上海默认列表），属于坏链接，故整条删除。
--
-- 口径：
--   * 只做软删（deleted=1），数据仍在表里，可随时改回 deleted=0 恢复；
--   * 判定依据唯一：ctrip_id 为空。有 ctrip_id 的一律保留并把链接规范成详情页；
--   * 删除后仍有 2008 家 / 59 个城市，且每个城市都至少有 11 家；
--   * 可重复执行（幂等）。
-- ============================================================
USE `wenlv_tourism`;

-- 1. 有 hotelId 的：链接统一规范成详情页，避免历史搜索页链接被后端沿用
UPDATE `hotel`
SET `meituan_url` = CONCAT('https://hotels.ctrip.com/hotels/', `ctrip_id`, '.html'),
    `ctrip_url`   = CONCAT('https://hotels.ctrip.com/hotels/', `ctrip_id`, '.html'),
    `update_time` = NOW()
WHERE `deleted` = 0
  AND `ctrip_id` IS NOT NULL AND `ctrip_id` <> ''
  AND (`meituan_url` IS NULL OR `meituan_url` NOT LIKE CONCAT('https://hotels.ctrip.com/hotels/', `ctrip_id`, '.html'));

-- 2. 没有 hotelId 的：软删
UPDATE `hotel`
SET `deleted` = 1,
    `update_time` = NOW()
WHERE `deleted` = 0
  AND (`ctrip_id` IS NULL OR `ctrip_id` = '');

-- 3. 结果自检
SELECT COUNT(*)                                                   AS total_alive,
       COUNT(DISTINCT `city`)                                     AS cities,
       SUM(`ctrip_id` IS NULL OR `ctrip_id` = '')                  AS without_ctrip,
       SUM(`meituan_url` LIKE 'https://hotels.ctrip.com/hotels/%.html') AS direct_links
FROM `hotel`
WHERE `deleted` = 0;
