-- ============================================================
-- 24_trip_plan_markdown.sql · 行程表增加 AI 规划原文列
-- 保存线路时写入 AI 回答的完整 Markdown，
-- 协作页「AI 行程计划」卡片用它展示"第一天该干嘛第二天该干嘛"。
-- 注意：MySQL 8 的 ALTER TABLE 不支持 IF NOT EXISTS，重复执行会报
-- Duplicate column name，属预期（说明已迁移过）。
-- ============================================================
USE `wenlv_tourism`;

ALTER TABLE `trip` ADD COLUMN `plan_markdown` MEDIUMTEXT NULL COMMENT 'AI规划原文（Markdown）' AFTER `start_date`;
