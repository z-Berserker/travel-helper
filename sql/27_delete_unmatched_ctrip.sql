-- 逻辑删除携程上查不到详情页的酒店（2026-12-08 反查结果 B/C 级，1728 家）
-- 这些酒店无携程详情页直链，点击"携程预订"只能落到频道首页，展示无意义
-- 恢复方式：UPDATE hotel SET deleted = 0 WHERE id IN (...本文件删除的 id...)
UPDATE hotel
SET deleted = 1, update_time = NOW()
WHERE deleted = 0
  AND (meituan_url IS NULL OR meituan_url = '' OR meituan_url NOT LIKE 'https://hotels.ctrip.com/hotels/%.html');
