-- ============================================================
-- 索引治理 EXPLAIN 证据查询（对应业务 Mapper 中的热点 SQL）
-- 执行前置：索引证据数据已生成；分别在回退旧索引和执行 04-index-governance.sql 之后运行一次
-- ============================================================

ANALYZE TABLE orders, order_item, product_review, refund, spu, groupon_define;

-- 1. 买家订单列表（OrderMapper.selectOrderList：user_id + status 过滤，按 created_at 倒序）
EXPLAIN
SELECT id, order_no, status, total_amount, payable_amount, created_at
FROM orders
WHERE user_id = 1 AND status = 3
ORDER BY created_at DESC
LIMIT 10;

-- 2. 待评价订单（OrderMapper.selectUnreviewedOrdersPage：NOT EXISTS product_review 子查询）
EXPLAIN
SELECT o.id, o.order_no, o.status, o.created_at
FROM orders o
WHERE o.user_id = 1 AND o.status = 3
  AND NOT EXISTS (SELECT 1 FROM product_review pr WHERE pr.order_id = o.id)
ORDER BY o.created_at DESC
LIMIT 10;

-- 3. 商家退款列表（RefundMapper.selectRefundVOsByStatusAndMerchantId：商家 + 状态过滤，按 applied_at 倒序）
EXPLAIN
SELECT id, order_id, amount, status, applied_at
FROM refund
WHERE merchant_id = 1 AND status = 0
ORDER BY applied_at DESC
LIMIT 10;

-- 4. 买家商品列表（SpuMapper.selectSpuList 主表过滤：上架 + 未删除 + 分类）
EXPLAIN
SELECT s.id, s.title, s.main_image, s.sales
FROM spu s
WHERE s.status = 1 AND s.deleted_flag = 0 AND s.category_id = 3
ORDER BY s.id DESC
LIMIT 10;

-- 5. 商品列表拼团预聚合（SpuMapper.selectSpuList 中 groupon_agg CTE）
EXPLAIN
SELECT spu_id, MIN(group_price) AS min_group_price, 1 AS has_groupon
FROM groupon_define
WHERE status = 1
  AND start_time <= NOW()
  AND end_time > NOW()
GROUP BY spu_id;
