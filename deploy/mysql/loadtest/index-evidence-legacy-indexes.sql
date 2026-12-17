-- ============================================================
-- 仅用于 EXPLAIN 证据对比（临时验证库）：
-- 把 01-schema.sql 中的新索引回退为索引治理前的结构，用于采集“改造前”执行计划
-- 采集完成后执行 deploy/mysql/init/04-index-governance.sql 恢复新索引，再采集“改造后”
-- 切勿在业务库执行本脚本
-- ============================================================

ALTER TABLE `orders`
  DROP INDEX `idx_user_created`,
  DROP INDEX `idx_merchant_created`,
  DROP INDEX `idx_created`,
  ADD INDEX `idx_user` (`user_id`),
  ADD INDEX `idx_merchant` (`merchant_id`);

ALTER TABLE `product_review` DROP INDEX `idx_order`;

ALTER TABLE `refund`
  DROP INDEX `idx_user_status_applied`,
  DROP INDEX `idx_merchant_status_applied`,
  DROP INDEX `idx_status_applied`,
  ADD INDEX `idx_user_status` (`user_id`, `status`),
  ADD INDEX `idx_merchant_status` (`merchant_id`, `status`);

ALTER TABLE `spu`
  DROP INDEX `idx_status_deleted_category`,
  ADD INDEX `idx_status` (`status`);

ALTER TABLE `groupon_define` DROP INDEX `idx_status_time`;
