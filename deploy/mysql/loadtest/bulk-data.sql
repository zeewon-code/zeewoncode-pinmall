-- ============================================================
-- 压测基础数据生成：1000 个 SPU / 3000 个 SKU
-- 说明：
--   1. 全部数据由序号推导，不使用 RAND()，每次生成结果完全一致，便于压测前后对比
--   2. 可重复执行：先删除 id 落在生成区间内的旧数据，再重新写入
--   3. 生成的 SPU 全部为上架状态，SKU 全部可售，保证能被打到
-- 用法：
--   docker cp deploy/mysql/loadtest/bulk-data.sql pinmall-mysql:/tmp/bulk-data.sql
--   docker exec pinmall-mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" --default-character-set=utf8mb4 pinmall < /tmp/bulk-data.sql'
-- ============================================================

DROP PROCEDURE IF EXISTS gen_bulk_dataset;

DELIMITER $$
CREATE PROCEDURE gen_bulk_dataset()
BEGIN
    DECLARE i INT DEFAULT 0;
    DECLARE j INT;
    DECLARE sid BIGINT;
    DECLARE cid BIGINT;
    DECLARE mid BIGINT;
    DECLARE category_cnt INT DEFAULT 1;
    DECLARE merchant_cnt INT DEFAULT 1;
    DECLARE price DECIMAL(10,2);

    SELECT COUNT(*) INTO category_cnt FROM category WHERE level = 2;
    SELECT COUNT(*) INTO merchant_cnt FROM merchant WHERE deleted_flag = 0;

    -- 清理上一轮生成的压测数据
    DELETE FROM sku WHERE id BETWEEN 200001 AND 203000;
    DELETE FROM spu WHERE id BETWEEN 100001 AND 101000;

    WHILE i < 1000 DO
        SET sid = 100001 + i;

        SELECT id INTO cid FROM (
            SELECT id, ROW_NUMBER() OVER (ORDER BY id) - 1 AS rn FROM category WHERE level = 2
        ) t WHERE rn = MOD(i, category_cnt);
        SELECT merchant_id INTO mid FROM (
            SELECT id AS merchant_id, ROW_NUMBER() OVER (ORDER BY id) - 1 AS rn
            FROM merchant WHERE deleted_flag = 0
        ) t WHERE rn = MOD(i, merchant_cnt);

        INSERT INTO spu (id, merchant_id, category_id, title, subtitle, main_image, images, details,
                         free_shipping, shipping_fee, sales, status, created_at, updated_at, deleted_flag)
        VALUES (sid, mid, cid,
                CONCAT('压测商品 ', LPAD(i + 1, 4, '0'), ' ',
                       ELT(MOD(i, 6) + 1, '手机', '耳机', '键盘', '显示器', '笔记本', '平板')),
                CONCAT('批量压测数据 #', i + 1),
                'https://img.alicdn.com/bao/uploaded/i4/1/O1CN01.jpg',
                NULL, NULL,
                IF(MOD(i, 4) = 0, 0, 1),
                IF(MOD(i, 4) = 0, 12.00, 0.00),
                MOD(i * 37, 5000),
                1, NOW(), NOW(), 0);

        SET j = 0;
        WHILE j < 3 DO
            SET price = ROUND(19.90 + MOD(i * 13 + j * 7, 480) * 1.5, 2);
            INSERT INTO sku (id, spu_id, specs, price, stock, locked_stock, image, status,
                             created_at, updated_at, deleted_flag)
            VALUES (200001 + i * 3 + j, sid,
                    ELT(j + 1, '标准版', '尊享版', '旗舰版'),
                    price,
                    500 + MOD(i * 11 + j, 1500),
                    0, NULL, 1, NOW(), NOW(), 0);
            SET j = j + 1;
        END WHILE;

        SET i = i + 1;
    END WHILE;
END$$
DELIMITER ;

CALL gen_bulk_dataset();
DROP PROCEDURE gen_bulk_dataset;

SELECT 'spu' AS tbl, COUNT(*) AS cnt FROM spu
UNION ALL SELECT 'sku', COUNT(*) FROM sku
UNION ALL SELECT 'spu_on_sale', COUNT(*) FROM spu WHERE status = 1 AND deleted_flag = 0;
