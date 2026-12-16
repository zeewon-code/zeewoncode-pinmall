-- ============================================================
-- 索引治理脚本（可重复执行）
-- 说明：
--   1. 新库在 01-schema.sql 之后执行时，各索引已存在，本脚本自动跳过
--   2. 已有数据库可手动执行本文件补齐联合索引并清理被前缀覆盖的旧单列索引
--   3. 新增索引均对应核心列表/分页查询的过滤条件与排序字段
-- ============================================================

-- 订单：买家/商家订单列表按用户/商家过滤并按 created_at 排序
SET @idx_exists = (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'orders' AND INDEX_NAME = 'idx_user_created');
SET @idx_ddl = IF(@idx_exists = 0,
  'ALTER TABLE `orders` ADD KEY `idx_user_created` (`user_id`,`created_at`)', 'SELECT 1');
PREPARE idx_stmt FROM @idx_ddl; EXECUTE idx_stmt; DEALLOCATE PREPARE idx_stmt;

SET @idx_exists = (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'orders' AND INDEX_NAME = 'idx_merchant_created');
SET @idx_ddl = IF(@idx_exists = 0,
  'ALTER TABLE `orders` ADD KEY `idx_merchant_created` (`merchant_id`,`created_at`)', 'SELECT 1');
PREPARE idx_stmt FROM @idx_ddl; EXECUTE idx_stmt; DEALLOCATE PREPARE idx_stmt;

-- 订单：管理端看板按时间区间统计 GMV / 订单数
SET @idx_exists = (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'orders' AND INDEX_NAME = 'idx_created');
SET @idx_ddl = IF(@idx_exists = 0,
  'ALTER TABLE `orders` ADD KEY `idx_created` (`created_at`)', 'SELECT 1');
PREPARE idx_stmt FROM @idx_ddl; EXECUTE idx_stmt; DEALLOCATE PREPARE idx_stmt;

-- 评价：订单列表/详情通过 EXISTS 子查询判断是否已评价
SET @idx_exists = (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'product_review' AND INDEX_NAME = 'idx_order');
SET @idx_ddl = IF(@idx_exists = 0,
  'ALTER TABLE `product_review` ADD KEY `idx_order` (`order_id`)', 'SELECT 1');
PREPARE idx_stmt FROM @idx_ddl; EXECUTE idx_stmt; DEALLOCATE PREPARE idx_stmt;

-- 退款：买家/商家/管理端退款列表按状态过滤并按 applied_at 排序
SET @idx_exists = (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'refund' AND INDEX_NAME = 'idx_user_status_applied');
SET @idx_ddl = IF(@idx_exists = 0,
  'ALTER TABLE `refund` ADD KEY `idx_user_status_applied` (`user_id`,`status`,`applied_at`)', 'SELECT 1');
PREPARE idx_stmt FROM @idx_ddl; EXECUTE idx_stmt; DEALLOCATE PREPARE idx_stmt;

SET @idx_exists = (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'refund' AND INDEX_NAME = 'idx_merchant_status_applied');
SET @idx_ddl = IF(@idx_exists = 0,
  'ALTER TABLE `refund` ADD KEY `idx_merchant_status_applied` (`merchant_id`,`status`,`applied_at`)', 'SELECT 1');
PREPARE idx_stmt FROM @idx_ddl; EXECUTE idx_stmt; DEALLOCATE PREPARE idx_stmt;

SET @idx_exists = (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'refund' AND INDEX_NAME = 'idx_status_applied');
SET @idx_ddl = IF(@idx_exists = 0,
  'ALTER TABLE `refund` ADD KEY `idx_status_applied` (`status`,`applied_at`)', 'SELECT 1');
PREPARE idx_stmt FROM @idx_ddl; EXECUTE idx_stmt; DEALLOCATE PREPARE idx_stmt;

-- 商品：买家商品列表按上架/未删除/分类过滤
SET @idx_exists = (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'spu' AND INDEX_NAME = 'idx_status_deleted_category');
SET @idx_ddl = IF(@idx_exists = 0,
  'ALTER TABLE `spu` ADD KEY `idx_status_deleted_category` (`status`,`deleted_flag`,`category_id`)', 'SELECT 1');
PREPARE idx_stmt FROM @idx_ddl; EXECUTE idx_stmt; DEALLOCATE PREPARE idx_stmt;

-- 拼团定义：商品列表预聚合查询按启用状态与活动时间过滤
SET @idx_exists = (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'groupon_define' AND INDEX_NAME = 'idx_status_time');
SET @idx_ddl = IF(@idx_exists = 0,
  'ALTER TABLE `groupon_define` ADD KEY `idx_status_time` (`status`,`start_time`,`end_time`)', 'SELECT 1');
PREPARE idx_stmt FROM @idx_ddl; EXECUTE idx_stmt; DEALLOCATE PREPARE idx_stmt;

-- 清理已被联合索引最左前缀覆盖的旧单列索引
SET @idx_exists = (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'orders' AND INDEX_NAME = 'idx_user');
SET @idx_ddl = IF(@idx_exists > 0,
  'ALTER TABLE `orders` DROP INDEX `idx_user`', 'SELECT 1');
PREPARE idx_stmt FROM @idx_ddl; EXECUTE idx_stmt; DEALLOCATE PREPARE idx_stmt;

SET @idx_exists = (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'orders' AND INDEX_NAME = 'idx_merchant');
SET @idx_ddl = IF(@idx_exists > 0,
  'ALTER TABLE `orders` DROP INDEX `idx_merchant`', 'SELECT 1');
PREPARE idx_stmt FROM @idx_ddl; EXECUTE idx_stmt; DEALLOCATE PREPARE idx_stmt;

SET @idx_exists = (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'refund' AND INDEX_NAME = 'idx_user_status');
SET @idx_ddl = IF(@idx_exists > 0,
  'ALTER TABLE `refund` DROP INDEX `idx_user_status`', 'SELECT 1');
PREPARE idx_stmt FROM @idx_ddl; EXECUTE idx_stmt; DEALLOCATE PREPARE idx_stmt;

SET @idx_exists = (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'refund' AND INDEX_NAME = 'idx_merchant_status');
SET @idx_ddl = IF(@idx_exists > 0,
  'ALTER TABLE `refund` DROP INDEX `idx_merchant_status`', 'SELECT 1');
PREPARE idx_stmt FROM @idx_ddl; EXECUTE idx_stmt; DEALLOCATE PREPARE idx_stmt;

SET @idx_exists = (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'spu' AND INDEX_NAME = 'idx_status');
SET @idx_ddl = IF(@idx_exists > 0,
  'ALTER TABLE `spu` DROP INDEX `idx_status`', 'SELECT 1');
PREPARE idx_stmt FROM @idx_ddl; EXECUTE idx_stmt; DEALLOCATE PREPARE idx_stmt;
