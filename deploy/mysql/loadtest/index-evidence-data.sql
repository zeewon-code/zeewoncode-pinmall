-- ============================================================
-- 索引治理 EXPLAIN 证据数据（确定性生成，不使用 RAND()，可重复执行）
-- 说明：
--   1. 仅用于临时验证库，不依赖业务种子 ID，不对线上/本地业务库执行
--   2. 先执行 01-schema.sql、02-seed.sql、deploy/mysql/loadtest/bulk-data.sql
--   3. 生成数据：
--      orders 10000 条、order_item 10000 条、product_review 8000 条（每 5 单留 1 单未评价）
--      refund 3000 条、groupon_define 3000 条、额外 spu 8000 条（用于商品列表过滤）
--   4. 所有日期使用固定基准时间推导，不含当前时间，保证每次生成结果一致
-- ============================================================

DROP PROCEDURE IF EXISTS gen_index_evidence;

DELIMITER $$
CREATE PROCEDURE gen_index_evidence()
BEGIN
    DECLARE i INT DEFAULT 0;
    DECLARE base_time DATETIME DEFAULT '2026-12-01 00:00:00';

    -- 清理本轮生成的数据，保证可重复执行
    DELETE FROM refund WHERE id BETWEEN 600001 AND 603000;
    DELETE FROM product_review WHERE id BETWEEN 1000001 AND 1010000;
    DELETE FROM order_item WHERE id BETWEEN 800001 AND 810000;
    DELETE FROM orders WHERE id BETWEEN 500001 AND 510000;
    DELETE FROM groupon_define WHERE id BETWEEN 700001 AND 703000;
    DELETE FROM spu WHERE id BETWEEN 300001 AND 308000;

    START TRANSACTION;

    SET i = 0;
    WHILE i < 10000 DO
        INSERT INTO orders (id, order_no, user_id, merchant_id, receiver_name, receiver_phone,
                            receiver_address, total_amount, discount_amount, shipping_fee, payable_amount,
                            status, created_at)
        VALUES (500001 + i,
                CONCAT('LT', LPAD(i + 1, 10, '0')),
                MOD(i, 100) + 1,
                MOD(i, 20) + 1,
                '压测用户',
                '13800000000',
                '压测地址',
                200.00,
                0.00,
                0.00,
                200.00,
                MOD(i, 7),
                DATE_SUB(base_time, INTERVAL i * 3 MINUTE));

        INSERT INTO order_item (id, order_id, spu_id, sku_id, title, specs, image,
                                price, quantity, amount, created_at)
        VALUES (800001 + i,
                500001 + i,
                100001 + MOD(i, 1000),
                200001 + MOD(i, 3000),
                '压测商品',
                '标准版',
                NULL,
                200.00,
                1,
                200.00,
                DATE_SUB(base_time, INTERVAL i * 3 MINUTE));

        IF MOD(i, 5) <> 0 THEN
            INSERT INTO product_review (id, order_id, order_item_id, user_id, spu_id,
                                        rating, content, created_at)
            VALUES (1000001 + i,
                    500001 + i,
                    800001 + i,
                    MOD(i, 100) + 1,
                    100001 + MOD(i, 1000),
                    MOD(i, 5) + 1,
                    CONCAT('压测评价 ', i + 1),
                    DATE_SUB(base_time, INTERVAL i * 3 MINUTE));
        END IF;

        SET i = i + 1;
    END WHILE;

    SET i = 0;
    WHILE i < 3000 DO
        INSERT INTO refund (id, refund_no, order_id, order_no, user_id, merchant_id,
                            amount, reason_type, reason_desc, status, applied_at,
                            refund_type, return_status)
        VALUES (600001 + i,
                CONCAT('LTR', LPAD(i + 1, 9, '0')),
                500001 + MOD(i, 10000),
                CONCAT('LT', LPAD(MOD(i, 10000) + 1, 10, '0')),
                MOD(i, 100) + 1,
                MOD(i, 20) + 1,
                50.00,
                1,
                '压测退款',
                MOD(i, 5),
                DATE_SUB(base_time, INTERVAL i MINUTE),
                IF(MOD(i, 2) = 0, 1, 2),
                0);
        SET i = i + 1;
    END WHILE;

    SET i = 0;
    WHILE i < 3000 DO
        INSERT INTO groupon_define (id, sku_id, spu_id, group_price, target_count, expire_hours,
                                    start_time, end_time, status, created_at)
        VALUES (700001 + i,
                200001 + MOD(i, 3000),
                100001 + MOD(i, 1000),
                199.00,
                2,
                24,
                DATE_SUB('2026-12-17 00:00:00', INTERVAL MOD(i, 30) DAY),
                DATE_ADD(DATE_SUB('2026-12-17 00:00:00', INTERVAL MOD(i, 30) DAY), INTERVAL 10 DAY),
                IF(MOD(i, 10) = 0, 0, 1),
                '2026-12-01 00:00:00');
        SET i = i + 1;
    END WHILE;

    SET i = 0;
    WHILE i < 8000 DO
        INSERT INTO spu (id, merchant_id, category_id, title, subtitle, main_image, images, details,
                         free_shipping, shipping_fee, sales, status, created_at, updated_at, deleted_flag)
        VALUES (300001 + i,
                1,
                3 + MOD(i, 2),
                CONCAT('索引证据商品 ', LPAD(i + 1, 5, '0')),
                '批量索引验证数据',
                NULL,
                NULL,
                NULL,
                1,
                0.00,
                MOD(i * 17, 5000),
                1,
                DATE_SUB(base_time, INTERVAL i MINUTE),
                DATE_SUB(base_time, INTERVAL i MINUTE),
                0);
        SET i = i + 1;
    END WHILE;

    COMMIT;
END$$
DELIMITER ;

CALL gen_index_evidence();
DROP PROCEDURE gen_index_evidence;

SELECT 'orders' AS tbl, COUNT(*) AS cnt FROM orders
UNION ALL SELECT 'order_item', COUNT(*) FROM order_item
UNION ALL SELECT 'product_review', COUNT(*) FROM product_review
UNION ALL SELECT 'refund', COUNT(*) FROM refund
UNION ALL SELECT 'groupon_define', COUNT(*) FROM groupon_define
UNION ALL SELECT 'spu', COUNT(*) FROM spu;
