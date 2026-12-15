-- ============================================================
-- 秒杀模块初始化脚本
-- 说明：
--   1. Docker MySQL 首次启动时会按文件名顺序执行本目录下的 .sql
--   2. 本文件可重复执行，表使用 IF NOT EXISTS，种子数据使用 UPSERT
--   3. 已有数据库也可以手动执行本文件完成初始化
-- ============================================================

CREATE TABLE IF NOT EXISTS `seckill_activity` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `merchant_id` bigint unsigned NOT NULL COMMENT '所属商家',
  `title` varchar(64) NOT NULL COMMENT '活动名称',
  `start_time` datetime NOT NULL COMMENT '开始时间',
  `end_time` datetime NOT NULL COMMENT '结束时间',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '0停用 1启用',
  `deleted_flag` tinyint NOT NULL DEFAULT '0' COMMENT '0正常 1商家已删除（逻辑删除）',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_merchant` (`merchant_id`),
  KEY `idx_time` (`start_time`,`end_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='秒杀活动表';

-- 已有数据库升级：老表补充 merchant_id 和索引
SET @merchant_col_exists = (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'seckill_activity'
    AND COLUMN_NAME = 'merchant_id'
);
SET @merchant_col_ddl = IF(
  @merchant_col_exists = 0,
  'ALTER TABLE `seckill_activity` ADD COLUMN `merchant_id` bigint unsigned NOT NULL DEFAULT 0 AFTER `id`',
  'SELECT 1'
);
PREPARE merchant_col_stmt FROM @merchant_col_ddl;
EXECUTE merchant_col_stmt;
DEALLOCATE PREPARE merchant_col_stmt;

SET @merchant_idx_exists = (
  SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'seckill_activity'
    AND INDEX_NAME = 'idx_merchant'
);
SET @merchant_idx_ddl = IF(
  @merchant_idx_exists = 0,
  'ALTER TABLE `seckill_activity` ADD KEY `idx_merchant` (`merchant_id`)',
  'SELECT 1'
);
PREPARE merchant_idx_stmt FROM @merchant_idx_ddl;
EXECUTE merchant_idx_stmt;
DEALLOCATE PREPARE merchant_idx_stmt;

-- 已有数据库升级：老表补充 deleted_flag（商家删除活动改为逻辑删除，订单退款仍需回查活动与秒杀商品）
SET @deleted_col_exists = (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'seckill_activity'
    AND COLUMN_NAME = 'deleted_flag'
);
SET @deleted_col_ddl = IF(
  @deleted_col_exists = 0,
  'ALTER TABLE `seckill_activity` ADD COLUMN `deleted_flag` tinyint NOT NULL DEFAULT ''0'' COMMENT ''0正常 1商家已删除（逻辑删除）'' AFTER `status`',
  'SELECT 1'
);
PREPARE deleted_col_stmt FROM @deleted_col_ddl;
EXECUTE deleted_col_stmt;
DEALLOCATE PREPARE deleted_col_stmt;

CREATE TABLE IF NOT EXISTS `seckill_sku` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `activity_id` bigint unsigned NOT NULL,
  `sku_id` bigint unsigned NOT NULL,
  `seckill_price` decimal(10,2) NOT NULL COMMENT '秒杀价，服务端为准',
  `total_stock` int NOT NULL COMMENT '秒杀总库存',
  `available_stock` int NOT NULL COMMENT '剩余库存，最终真相',
  `per_user_limit` int NOT NULL DEFAULT '1' COMMENT '每人限购',
  `reserved_flag` tinyint NOT NULL DEFAULT '1' COMMENT '是否已从普通SKU库存划走 1是 0否',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_activity_sku` (`activity_id`,`sku_id`),
  KEY `idx_activity` (`activity_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='秒杀商品表';

-- 已有数据库升级：老表补充 reserved_flag（秒杀库存是否已从普通 SKU 划走）
SET @reserved_col_exists = (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'seckill_sku'
    AND COLUMN_NAME = 'reserved_flag'
);
SET @reserved_col_ddl = IF(
  @reserved_col_exists = 0,
  'ALTER TABLE `seckill_sku` ADD COLUMN `reserved_flag` tinyint NOT NULL DEFAULT ''1'' COMMENT ''是否已从普通SKU库存划走 1是 0否'' AFTER `per_user_limit`',
  'SELECT 1'
);
PREPARE reserved_col_stmt FROM @reserved_col_ddl;
EXECUTE reserved_col_stmt;
DEALLOCATE PREPARE reserved_col_stmt;

CREATE TABLE IF NOT EXISTS `seckill_order` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `request_id` varchar(64) NOT NULL COMMENT '前端生成的幂等号',
  `user_id` bigint unsigned NOT NULL,
  `activity_id` bigint unsigned NOT NULL,
  `seckill_sku_id` bigint unsigned NOT NULL,
  `order_id` bigint unsigned DEFAULT NULL COMMENT '创建成功后的订单id',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0处理中 1成功 2失败/已关闭',
  `fail_reason` varchar(128) DEFAULT NULL,
  `success_key` varchar(64)
      GENERATED ALWAYS AS (
          IF(`status` = 1, CONCAT(`user_id`, ':', `seckill_sku_id`), NULL)
      ) STORED COMMENT '仅成功记录参与唯一约束',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_request` (`request_id`),
  UNIQUE KEY `uk_user_sku_success` (`success_key`),
  KEY `idx_order` (`order_id`),
  KEY `idx_status_created` (`status`,`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='秒杀下单记录表';

-- ------------------------------------------------------------
-- 演示数据：活动 1 进行中，活动 2 即将开始
-- 使用 NOW() 计算时间，重复执行时会刷新为相对当前时间
-- ------------------------------------------------------------
INSERT INTO `seckill_activity` (`id`,`merchant_id`,`title`,`start_time`,`end_time`,`status`)
VALUES
  (1, 1, '限时秒杀 · 测试智能电视', DATE_SUB(NOW(), INTERVAL 1 HOUR), DATE_ADD(NOW(), INTERVAL 7 DAY), 1),
  (2, 1, '预告 · 测试智能电视第二波', DATE_ADD(NOW(), INTERVAL 1 DAY), DATE_ADD(NOW(), INTERVAL 2 DAY), 1)
ON DUPLICATE KEY UPDATE
  `merchant_id` = VALUES(`merchant_id`),
  `title` = VALUES(`title`),
  `start_time` = VALUES(`start_time`),
  `end_time` = VALUES(`end_time`),
  `status` = VALUES(`status`);

INSERT INTO `seckill_sku` (`id`,`activity_id`,`sku_id`,`seckill_price`,`total_stock`,`available_stock`,`per_user_limit`,`reserved_flag`)
VALUES
  (1, 1, 117, 2599.00, 50, 50, 1, 0),
  (2, 2, 120, 1599.00, 30, 30, 1, 0)
ON DUPLICATE KEY UPDATE
  `seckill_price` = VALUES(`seckill_price`),
  `total_stock` = VALUES(`total_stock`),
  `available_stock` = VALUES(`available_stock`),
  `per_user_limit` = VALUES(`per_user_limit`),
  `reserved_flag` = VALUES(`reserved_flag`);
