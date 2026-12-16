# 测试脚本

四个脚本用于本地回归，默认连接 `http://localhost:8080`，测试账号与库存 SKU 可通过参数覆盖。

| 脚本 | 作用 | 是否修改数据 |
|---|---|---|
| `smoke.ps1` | 三端 48 个只读接口冒烟，任一接口返回非 200 即退出码 1 | 否 |
| `regression.ps1` | 主链路：加购→下单→支付→发货→收货→评价；下单→支付→申请退款→商家同意；未加购直接下单→取消 | 是（创建订单/退款单） |
| `concurrency.ps1` | 库存并发扣减、重复领券、重复退款、重复支付 | 是（创建订单/退款单、领取一张券） |
| `seckill-concurrency.ps1` | 秒杀并发：同一用户重复抢购、多用户并发防超卖、Redis/DB/订单三方一致性 | 是（创建秒杀订单并扣减库存） |

## 使用前提

- 后端已启动（8080），前端非必需；Docker Compose 部署时后端未映射到宿主机，请加 `-Base http://localhost/api`（由 web 容器的 Nginx 转发）
- Nginx 层按客户端 IP 分接口限流（普通接口 30r/s、登录注册 20r/min、验证码 10r/min、秒杀下单 10r/s），超出返回 HTTP 429；通过 Nginx 跑高并发脚本时出现 429 属于限流预期，压测或全量并发验证建议直接指向后端 8080
- 已存在测试数据：买家 `13900000001/123456`、商家 `13900000003/123456`、管理员 `13900000009/123456`（如账号不同用参数覆盖）
- `regression.ps1` / `concurrency.ps1` 需要默认收货地址（默认 `AddressId=8`）与指定 SKU（默认 `SkuId=117`，测试智能电视绿色规格）
- `concurrency.ps1` 的库存用例需要本机 `mysql` 命令行，目标库通过 `-DbHost` / `-DbPort` / `-DbUser` / `-DbPass` 指定；Docker 环境为 `-DbPort 3307`
- `seckill-concurrency.ps1` 需要 `-DbPass` 与 `-RedisPassword`，并依赖 `docker` 命令读取 Redis；默认使用 `13800000101` ~ `13800000160` 这 60 个秒杀测试账号，需保证秒杀活动进行中，且普通 SKU 可售库存不少于秒杀库存
- `regression.ps1` 与 `concurrency.ps1` 都会在余额低于 20000 时自动充值，不需要手工准备余额
- `regression.ps1` 会在余额低于 20000 时自动充值，不需要手工准备余额

## 示例

```powershell
powershell -ExecutionPolicy Bypass -File scripts/smoke.ps1
powershell -ExecutionPolicy Bypass -File scripts/regression.ps1
powershell -ExecutionPolicy Bypass -File scripts/concurrency.ps1 -CouponId 14
```

## 验收流程（固定顺序）

按以下顺序执行，避免写数据脚本互相干扰，并便于把失败归因到具体步骤：

1. `smoke.ps1`（只读）：先确认三端 48 个接口基线正常，不修改任何数据。
2. `regression.ps1`（写）：主链路 + 退款链路 + 未加购直接下单。
3. `concurrency.ps1`（写）：并发库存/领券/退款/支付；T2 需要一张未领取过的券，T1 会临时调整库存。
4. `seckill-concurrency.ps1`（写）：秒杀重复抢购、并发防超卖与三方一致性；放在最后执行，因为它会消耗秒杀库存。
5. 清理：脚本产生的订单、退款单、支付单、物流、评价、通知与领券记录不会自动删除；验收后按订单号清理，并回补对应 SKU 库存与 SPU 销量。

> 为什么固定顺序：smoke 只读，适合作为基线；regression 与 concurrency 都会创建订单并消耗库存/券。先跑并发会改变券和库存状态，导致后续 regression 失败时难以判断是功能问题还是数据被前置脚本改动。

## 说明

- `concurrency.ps1` 的 T1 直接对 `sku` 表发起 10 个并发的条件更新（与 `lockStock` 同一条 SQL 语义），验证 `locked_stock` 不会超过 `stock`；执行前后会恢复原库存值。
- T2 需要一张当前用户**未领取过**的优惠券（默认 coupon id 14），若已被领取会返回 0 次成功，请换一张或清理 `user_coupon` 记录。
- 脚本必须保存为 **UTF-8 with BOM**：PowerShell 5.1 读取无 BOM 的 UTF-8 文件时按 GBK 解析，中文注释会吞掉换行，导致注释后的第一行代码失效且不报错。
