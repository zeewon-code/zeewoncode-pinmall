# PinMall 压测基线记录

> 记录时间：2026-12-15
> 用途：作为后续性能改造（多级缓存、索引治理、限流熔断）的对比基线

---

## 一、测试环境

| 项 | 配置 |
|---|---|
| 机器 | i5-13500H（12 核 16 线程）/ 32 GB / Windows |
| 容器运行时 | Docker Desktop（WSL2） |
| 服务栈 | nginx 80 → server 8080 → MySQL 8.4 / Redis 7 / RabbitMQ 3.13 |
| 应用 | Spring Boot 3.3.4 + JDK 21 + MyBatis + Druid |
| 压测工具 | JMeter 5.5（非 GUI 模式） |
| 压测端位置 | **同一台机器**（与被测服务、Docker Desktop 共享 CPU） |

## 二、测试数据

由 `deploy/mysql/loadtest/bulk-data.sql` 确定性生成，不使用 `RAND()`，每次生成结果完全一致：

| 表 | 数量 |
|---|---|
| spu | 1,007（其中上架 1,004） |
| sku | 3,011 |
| category | 11 |
| user | 12 |

## 三、压测场景

`scripts/load-test.jmx`，纯读链路，不产生订单和库存变更：

```
每个线程仅一次：登录 → 获取商品 ID 列表
循环执行：分类树 → 商品列表 → 商品详情（随机选 ID）
断言：HTTP 200 且业务码 $.code == 200
```

每轮持续 60 秒，ramp-up 5 秒。思考时间分两种档位：

- **真人节奏**：100–300ms 随机（默认配置）
- **极限吞吐**：固定 10ms（`-ThinkTime 10 -ThinkJitter 0`）

---

## 四、第一组：模拟真人节奏（思考时间 100–300ms）

### 4.1 数据库连接池修复前后（100 并发）

背景：`application.yml` 中配置的是 Druid（`max-active: 50`），但运行时实际使用 HikariCP 默认的 10 连接，配置从未生效。显式指定 `spring.datasource.type` 后复测。

| 接口 | 修复前 P95 | 修复后 P95 | 变化 |
|---|---|---|---|
| 总量（全部请求） | 92ms | **51ms** | -45% |
| 登录 | 786ms | 309ms | -61% |
| 分类树 | 57ms | 33ms | -42% |
| 商品列表 | 118ms | 70ms | -41% |
| 商品详情 | 74ms | 41ms | -45% |

| 并发 | 修复前 QPS / P99 | 修复后 QPS / P99 |
|---|---|---|
| 20 | 91 / 29ms | 91 / 42ms |
| 50 | 219 / 83ms | 225 / 54ms |
| 100 | 426 / 226ms | 444 / 117ms |

**结论**：连接池上限从 10 提升到 50 后，100 并发下 P95 下降 45%，全链路接口一致改善，证明瓶颈确实在数据库连接获取。

### 4.2 阶梯数据（修复后）

| 并发 | 请求数 | QPS | 平均 | P95 | P99 | 错误 |
|---|---|---|---|---|---|---|
| 10 | 2,709 | 45 | 11ms | 21ms | 35ms | 0 |
| 20 | 5,471 | 91 | 9ms | 18ms | 29ms | 0 |
| 50 | 13,515 | 225 | 8ms | 19ms | 54ms | 0 |
| 100 | 26,676 | 444 | 15ms | 51ms | 117ms | 0 |

在 200ms 级思考时间下，QPS 随并发近似线性增长，未出现饱和。

---

## 五、第二组：极限吞吐（思考时间固定 10ms）

| 并发 | 请求数 | QPS | 平均 | P95 | P99 | 最大 | 错误 |
|---|---|---|---|---|---|---|---|
| 50 | 50,975 | 850 | 39ms | 89ms | 129ms | 391ms | 0 |
| 100 | 51,482 | 858 | 94ms | 246ms | 364ms | 961ms | 0 |
| 200 | 51,103 | 852 | 209ms | 636ms | 979ms | 2,798ms | 0 |
| 500 | 49,236 | 821 | 572ms | 1,215ms | 1,904ms | 4,825ms | 0 |

**拐点在 50 并发。**

```
QPS:   850 → 858 → 852 → 821      吞吐持平，甚至略降
平均:   39 →  94 → 209 → 572ms    延迟随并发线性上升
```

这是典型的队列饱和：超过拐点后增加并发不会提升吞吐，只会让请求排队更久。

---

## 六、第三组：Tomcat 线程池 200 → 400

怀疑 Tomcat 默认线程数（200）是限制因素，调整为 400 后复测：

| 并发 | max=200 QPS / P95 | max=400 QPS / P95 |
|---|---|---|
| 200 | 852 / 636ms | 801 / 703ms |
| 500 | 821 / 1,215ms | 855 / 1,760ms |

**结论：加线程无效，尾部延迟反而变差。** 已回退为默认 200。

---

## 七、资源侧观测

| 指标 | 数值 | 判断 |
|---|---|---|
| server CPU 峰值 | **0.35–0.4 核** | 远未跑满，非 CPU 瓶颈 |
| 系统 CPU 峰值 | 0.686 | 接近 70%，同机 JMeter 占用明显 |
| JVM 堆峰值 | 265 MB | 健康 |
| GC（10 分钟） | 238 次 / 累计停顿 1.7s | 可忽略 |
| 缓存命中率 | 99.96% | 读链路几乎全部命中 Redis |
| Tomcat 忙线程峰值 | 400 / 400（max=400 时） | 线程全部 busy |
| Tomcat 连接数峰值 | 473 | — |
| MySQL 连接峰值 | 9（含计数会话） | Druid 池未排队 |

## 八、结论

1. **本地同机压测下，买家读链路吞吐上限约 850 QPS，拐点出现在 50 并发。**
2. **瓶颈不在服务端处理能力。** 服务端仅用 0.35–0.4 核，GC 可忽略；Tomcat 400 个线程全部 busy 但 CPU 几乎空闲，说明线程在等待写回 socket——压测端消费不过来，形成 TCP 背压。
3. **加线程无效。** 线程池 200→400 后 QPS 无变化、P95 反而从 1,215ms 升到 1,760ms，多出的线程只是在更长地排队。
4. **连接池修复是唯一已验证有效的优化**，100 并发 P95 下降 45%。
5. **真人节奏与极限吞吐是两组不同口径的数据**，不能混用：同一系统 100 并发下，前者 444 QPS / P95 51ms，后者 858 QPS / P95 246ms。

## 九、局限

| 因素 | 影响 |
|---|---|
| 压测端与被测端同机 | 共享 CPU，测出的是相对值，不是绝对容量 |
| 本机 12 核 16 线程 32 GB | 远好于线上 4 核 4G，数字偏乐观 |
| 数据量 1000 SPU | 真实电商可能是百万级，索引与分页表现不同 |
| 单实例、无分布式 | 未覆盖多副本与一致性 |
| 只读链路 | 未覆盖下单、支付、秒杀等写路径 |
| 每轮 60 秒 | 长周期 GC、内存增长、连接泄漏测不出 |
| 缓存命中 99.96% | 未覆盖穿透/击穿等极端场景 |

**要测出服务端真实上限，必须使用独立的压测机。** 继续在本单调参只会测到客户端噪声。

## 十、复现方式

```powershell
# 1. 生成压测数据（确定性，可重复执行）
docker cp deploy/mysql/loadtest/bulk-data.sql pinmall-mysql:/tmp/bulk-data.sql
docker exec pinmall-mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" --default-character-set=utf8mb4 pinmall < /tmp/bulk-data.sql'

# 2. 真人节奏基线
powershell -ExecutionPolicy Bypass -File scripts/load-test.ps1 -Port 80 -Users 50 -Duration 60

# 3. 极限吞吐
powershell -ExecutionPolicy Bypass -File scripts/load-test.ps1 -Port 80 -Users 50 -Duration 60 -ThinkTime 10 -ThinkJitter 0
```

原始结果保存在 `data/loadtest/`（已 gitignore，不提交仓库）。

---

## 十一、索引治理前后 EXPLAIN 对比（2026-12-17）

> 目的：验证 `deploy/mysql/init/04-index-governance.sql` 中联合索引对核心查询的作用。
> 方式：在临时 MySQL 8.4 容器中生成确定性数据，先回退为改造前索引结构执行 `EXPLAIN`，再执行索引治理脚本后再次执行同一批 `EXPLAIN`。
> 数据规模：`orders` 10000、`order_item` 10000、`product_review` 8000（每 5 单留 1 单未评价）、`refund` 3000、`groupon_define` 3003、`spu` 9007（`bulk-data.sql` 1000 条 + 证据数据 8000 条）。

| # | 查询场景 | 改造前（旧索引结构） | 改造后（联合索引） | 结论 |
|---|---|---|---|---|
| 1 | 买家订单列表：`orders WHERE user_id=1 AND status=3 ORDER BY created_at DESC` | `index_merge(idx_user, idx_status)`，`rows=14`，`Using filesort` | `ref idx_user_created`，`rows=100`，`Backward index scan`，无 `filesort` | 消除 `index_merge` 与排序，按 `(user_id, created_at)` 有序读取；`rows` 为预估扫描量，实际过滤后约 14 行 |
| 2 | 待评价订单：`NOT EXISTS (SELECT 1 FROM product_review pr WHERE pr.order_id = o.id)` | `MATERIALIZED pr`：`type=ALL`，`key=NULL`，`rows≈8154` | `pr`：`type=ref`，`key=idx_order`，`ref=o.id`，`rows=1`，`Using index; Not exists` | 子查询由物化 + 全表扫描变为按 `order_id` 索引查找，收益最明显 |
| 3 | 商家退款列表：`refund WHERE merchant_id=1 AND status=0 ORDER BY applied_at DESC` | `ref idx_merchant_status`，`rows=150`，`Using filesort` | `ref idx_merchant_status_applied`，`rows=150`，`Backward index scan` | 消除 `filesort`，按 `applied_at` 倒序直接读取 |
| 4 | 买家商品列表：`spu WHERE status=1 AND deleted_flag=0 AND category_id=3 ORDER BY id DESC` | `ref idx_category`，`rows=4000`，`filtered=9.96%` | 仍选择 `idx_category`，`rows=4000`，`filtered=5.00%` | 该查询下优化器仍选择 `idx_category` 以满足按 `id` 倒序扫描，`idx_status_deleted_category` 未被选中 |
| 5 | 商品列表拼团预聚合：`groupon_define WHERE status=1 AND start_time<=NOW() AND end_time>NOW() GROUP BY spu_id` | `index idx_spu`，`rows=3003` | 仍选择 `idx_spu`，`rows=3003` | 样本分布下优化器仍走 `idx_spu` 全索引扫描，`idx_status_time` 未被选中 |

**结论与后续**：

1. 对订单列表、待评价子查询、商家退款列表三类核心查询，联合索引效果明确：消除 `filesort` / `index_merge`，并把相关子查询从物化全表扫描改为 `ref` 索引查找，其中 `product_review.idx_order` 收益最大。
2. `spu.idx_status_deleted_category` 与 `groupon_define.idx_status_time` 在本次样本中未被优化器选中（既有 `idx_category`、`idx_spu` 已可用，且当前数据分布下代价更低）。这说明**索引是否生效必须以真实 SQL 的 `EXPLAIN` 为准**；后续可结合生产数据量用 `EXPLAIN ANALYZE` 复核，必要时调整列顺序或清理未使用索引。
3. 复现方式（仅临时容器，不动本地业务库）：

```bash
docker run -d --name pinmall-index-evidence \
  -e MYSQL_ROOT_PASSWORD=evidencepw -e MYSQL_DATABASE=pinmall mysql:8.4

# 等待容器就绪后依次导入以下脚本（mysql 客户端从标准输入读取）：
# deploy/mysql/init/01-schema.sql
# deploy/mysql/init/02-seed.sql
# deploy/mysql/loadtest/bulk-data.sql
# deploy/mysql/loadtest/index-evidence-legacy-indexes.sql  # 回退为改造前索引
# deploy/mysql/loadtest/index-evidence-data.sql           # 确定性生成证据数据
# deploy/mysql/loadtest/index-evidence-explain.sql        # 采集改造前执行计划（BEFORE）
# deploy/mysql/init/04-index-governance.sql               # 执行索引治理
# deploy/mysql/loadtest/index-evidence-explain.sql        # 再次采集执行计划（AFTER）
docker rm -f pinmall-index-evidence
```
