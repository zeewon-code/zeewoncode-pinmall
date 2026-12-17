# 拼汇商城 PinMall

一个前后端分离的三端电商项目，包含买家端、商家端与平台管理端，覆盖商品、交易、营销、售后与消息通知等核心链路。

## 在线 Demo

- 访问地址：<http://1.12.228.198/>
- 三端共用同一登录入口，登录后按角色自动跳转到对应工作台

| 角色 | 入口路径 | 主要功能 |
|---|---|---|
| 买家 | `/` | 商品浏览、购物车、下单支付、拼团、秒杀、退款售后 |
| 商家 | `/merchant` | 商品与库存、订单发货、退款审核、拼团与秒杀管理 |
| 管理员 | `/admin` | 用户与店铺审核、商品监督、订单监管、营销与评价管理 |

> Demo 部署在个人云服务器，数据会不定期重置，请勿填写真实手机号或支付信息。如需测试账号，可在页面直接注册新账号。

## 界面预览

> 以下截图来自在线 Demo（1440px 宽度），三端共用一套设计令牌：品牌色、8pt 间距、44px 触控目标、150–300ms 过渡动效。

### 买家端

**首页**

![买家首页](docs/screenshots/home.jpg)

**商品列表**

![商品列表](docs/screenshots/products.jpg)

**商品详情**

![商品详情](docs/screenshots/product-detail.jpg)

**我的订单**

![我的订单](docs/screenshots/orders.jpg)

### 管理端

**平台看板**

![平台看板](docs/screenshots/admin.jpg)

## 技术栈

**后端**

- Java 21 + Spring Boot 3.3.4
- Spring Security + JWT
- MyBatis + PageHelper
- MySQL 8 + Redis 7 + RabbitMQ 3.13
- Redisson（分布式锁、限流）
- Actuator + Micrometer + Prometheus（可选 Grafana 看板）
- Maven 多模块

**前端**

- Vue 3 + Vite
- Vue Router + Pinia
- Element Plus（组件按需引入，命令式 API 样式手动引入）
- Axios

## 功能特性

### 买家端（`/`）

- 注册、登录、忘记密码
- 商品分类、商品列表（分类 / 关键词 / 价格与销量筛选、排序）、商品详情（SPU / SKU，展示包邮 / 运费）
- 店铺搜索与店铺主页：搜索商家并进入店铺商品区，冻结或关闭的店铺自动过滤
- 限时秒杀：活动倒计时、库存进度、每人限购 1 件、立即抢购、结果轮询，冻结或关闭店铺的活动自动过滤
- 购物车、确认订单（优惠券、运费）、订单支付、待付款倒计时
- 订单列表 / 详情、物流轨迹、确认收货、售后期限（确认收货后 7 天内可申请退货退款）
- 退款 / 售后（含退货物流填写与轨迹、商家同意退货后寄回前可取消退货）、评价 / 待评价 / 我的评价记录
- 优惠券领取与我的优惠券
- 拼团：开团、参团、待成团状态与退款、团长取消拼团、我的拼团（含失败 / 取消记录）
- 商品收藏、收货地址、消息中心、个人中心（昵称 / 头像编辑）
- 申请开店：提交申请 → 管理员审核 → 收到通知后买家确认开店（需店铺名称全站唯一，且无未完成订单和处理中的退款）

### 商家端（`/merchant`）

- 商家入驻、店铺信息维护
- 经营看板：销售额、订单、待发货、低库存
- 商品管理：发布 / 编辑 / 上下架 / SKU 与库存、包邮与固定运费设置
- 秒杀管理：选择商品与规格、配置秒杀价与库存（每人限购固定 1 件），启用 / 停用 / 删除（仅限已停用），未开始的活动支持编辑
- 订单管理、发货与物流，待发货订单可取消并原路退款
- 消息通知：退货寄回、售后等消息提醒与未读角标
- 退款审核（含退货物流轨迹、确认收货）、拼团管理（停用后进行中团失败并自动退款）、评价管理

### 管理端（`/admin`）

- 平台看板与退款运营看板
- 用户管理、店铺管理（开店申请审核）、分类管理（新增校验父分类存在，仅支持两级）
- 商品监督、订单与退款监管
- 拼团监控、优惠券管理、评价监管
- 秒杀看板：全平台活动、参与商家、库存、成功订单与成交金额（只读）

### 平台能力

- Redis 缓存：分类树、首页商品列表、商品详情，支持互斥重建与防穿透 / 雪崩
- 鉴权缓存：用户状态与角色缓存到 Redis（TTL 5 分钟），冻结 / 解冻、开店升级时主动失效，兼顾鉴权性能与冻结即时生效
- 秒杀链路：requestId 幂等返回、Redis Lua 原子预扣、MySQL 条件扣减、RabbitMQ 异步下单与有限重试、失败补偿、超时 / 取消 / 退款库存回补、库存对账、秒杀库存与普通 SKU 库存物理独立
- 拼团链路：支付成功后才占用名额，满员成团；未成团、超时、团长取消或商家停用活动时自动失败并原路退款、回补库存与优惠券
- 退款物流：买家寄回后生成退货物流轨迹，买家和商家均可查看
- 运费规则：SPU 级包邮或固定运费；同店铺订单全部包邮免运费，存在不包邮商品时取最高运费
- Redisson：缓存重建锁、业务锁、定时任务锁、用户抢购限流
- 定时任务：订单支付超时、拼团过期、优惠券过期提醒、自动确认收货、物流轨迹、退货物流轨迹、秒杀库存对账、秒杀预留库存释放、已删除秒杀活动清理
- 本地文件上传与静态资源访问：支持 jpg/jpeg/png/webp/gif，校验上传场景、大小、Content-Type、扩展名与文件头魔数（文件内容需与扩展名一致）
- 安全边界：认证接口日志脱敏；Nginx 关闭 `server_tokens` 并统一返回 `X-Content-Type-Options`、`X-Frame-Options`、`Referrer-Policy`、`Permissions-Policy` 安全响应头
- 统一响应结构、全局异常处理、参数校验
- 余额账户与流水（支付、退款、充值）
- 可观测性：请求 traceId、健康检查、Prometheus 指标（HTTP QPS / P95 / 5xx、缓存命中率、秒杀结果、秒杀重试结果、死信队列深度、库存对账不一致、JVM）及告警规则
- SQL 治理：Druid StatFilter 统计慢 SQL（阈值 1000ms，合并参数化 SQL 并输出日志），MyBatis SQL 日志默认走 slf4j 不打印全量 SQL；订单 / 退款 / 评价 / 商品 / 拼团核心查询配置联合索引并清理被前缀覆盖的冗余单列索引
- 秒杀 Redis 兜底：限流或库存预扣阶段 Redis 异常时返回秒杀系统繁忙错误码（4106）并记录指标，预扣结果未知时不主动回滚，由对账任务兜底
- 多维度限流：Nginx 按 IP 分接口限流（普通接口 30r/s、登录注册 20r/min、验证码 10r/min、秒杀下单 10r/s，超出返回 HTTP 429 JSON）；应用层秒杀下单为「接口全局阈值（默认 100 次/秒）+ 单用户 5 秒间隔」双层限流
- 消息可靠性：发布确认 + 消费未知异常有限重试（延迟 1s / 5s / 15s，最多 3 次，依靠 requestId 幂等不重复下单）+ 重试耗尽或重投失败后回滚补偿并转入死信队列；业务异常与售罄不重试直接失败
- 运维配置：Docker Compose 各服务统一 json-file 日志轮转（单文件 10MB、最多 3 个），server / web 配置健康检查且 web 等待 server 健康后启动；Prometheus 内置告警规则覆盖服务宕机、5xx 比例、P95 延迟、秒杀系统错误 / 重试耗尽 / 死信积压 / 库存不一致、JVM 堆与缓存命中率

## 项目结构

```
pinmall
├── pinmall-common        # 通用常量、异常、响应结果、工具与校验
├── pinmall-pojo          # DTO / Entity / VO
├── pinmall-server        # Spring Boot 后端服务
│   ├── Dockerfile        # 后端镜像
│   └── src/main/java/com/zeewoncode/pinmall
│       ├── admin         # 管理端
│       ├── merchant      # 商家端
│       ├── buyer         # 买家端
│       ├── cache         # Redis 缓存与秒杀库存
│       ├── config        # 配置
│       ├── exception     # 全局异常与业务异常
│       ├── lock          # Redisson 分布式锁
│       ├── mapper        # MyBatis Mapper
│       ├── mq            # RabbitMQ 生产者与消费者
│       ├── security      # Spring Security + JWT
│       ├── storage       # 本地文件存储
│       ├── support       # 共享业务支撑
│       └── task          # 定时任务
├── pinmall_web           # Vue 3 前端工程
│   ├── Dockerfile        # 前端镜像
│   ├── nginx.conf        # 生产环境 Nginx 配置（反向代理与接口限流）
│   ├── rate-limit.conf   # Nginx 限流区域定义
│   ├── nginx-proxy.inc   # Nginx 公共代理配置片段
│   └── src
│       ├── api           # 接口封装（admin / merchant 及公共接口）
│       ├── views         # 页面（admin / merchant / buyer）
│       ├── layouts       # 三端布局
│       ├── router        # 路由
│       ├── stores        # Pinia 状态
│       └── utils         # 请求封装与工具
├── deploy                # 部署资源（MySQL 初始化与索引治理、压测/索引证据脚本、Prometheus 告警与 Grafana 看板）
├── docs                  # 接口文档与技术专题文档
├── scripts               # 接口冒烟、回归、并发与压测脚本
├── .github/workflows     # GitHub Actions CI（后端测试 + 前端构建）
├── docker-compose.yml    # 一键启动 MySQL / Redis / RabbitMQ / 后端 / 前端
├── .env.example          # 环境变量模板
└── data/uploads          # 本地上传文件目录（运行时生成，不纳入版本控制）
```

## 快速开始

### 环境要求

- Docker 方式：Docker Desktop（包含 Docker Compose）
- 本地方式：JDK 21、Maven 3.9+、Node.js 20.19+ 或 22+、MySQL 8、Redis 6+；RabbitMQ 3.13+（仅异步秒杀需要）

### 方式一：Docker Compose（推荐）

1. 准备环境变量

```powershell
Copy-Item .env.example .env
```

按需修改 `.env` 中的数据库密码、Redis 密码、RabbitMQ 账号密码、端口与秒杀模式。`.env` 已被 `.gitignore` 忽略，不会提交。

2. 构建并启动

```powershell
docker compose up -d --build
```

首次启动会自动拉取镜像、构建前后端，并在 MySQL 数据卷为空时执行 `deploy/mysql/init` 下的建表与初始化数据脚本。

3. 访问

- 前端：`http://localhost`
- 后端接口：`http://localhost/api`
- MySQL：`localhost:3307`（容器内 3306）
- Redis：`localhost:6380`（容器内 6379）
- RabbitMQ：`localhost:5672`，管理台 `http://localhost:15672`（账号密码见 `.env`）

4. 查看状态与日志

```powershell
docker compose ps
docker compose logs -f server
```

5. 停止与重置

```powershell
docker compose down       # 停止，保留数据
docker compose down -v    # 停止并删除 MySQL、Redis、RabbitMQ 数据卷（data/uploads 为宿主机目录挂载，不会被删除）
```

> 修改初始化 SQL 后需要 `docker compose down -v` 再启动，初始化脚本只在数据卷为空时执行。

### 升级已有部署

MySQL 初始化脚本只在数据卷为空时执行，因此已有部署升级时需要手动应用 DDL。例如秒杀库存解耦新增了 `seckill_sku.reserved_flag` 字段：

```bash
docker exec -i pinmall-mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" pinmall' <<'SQL'
ALTER TABLE seckill_sku
  ADD COLUMN reserved_flag tinyint NOT NULL DEFAULT '1'
  COMMENT '是否已从普通SKU库存划走 1是 0否' AFTER per_user_limit;
-- 历史活动创建时未从普通库存划走，统一标记为未预留，避免到期任务虚增库存
UPDATE seckill_sku SET reserved_flag = 0;
SQL
```

若字段已存在会报 `Duplicate column name`，此时跳过 `ALTER` 直接执行 `UPDATE`。执行完再重建镜像生效：

```powershell
docker compose up -d --build server web
```

商家删除活动改为逻辑删除后新增了 `seckill_activity.deleted_flag`，已有部署需要补这一列：

```bash
docker exec -i pinmall-mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" pinmall' <<'SQL'
ALTER TABLE seckill_activity
  ADD COLUMN deleted_flag tinyint NOT NULL DEFAULT '0'
  COMMENT '0正常 1商家已删除（逻辑删除）' AFTER status;
SQL
```

同样若报 `Duplicate column name` 说明已存在，直接跳过即可。重复执行 `deploy/mysql/init/03-seckill.sql` 也会自动补齐该列。

索引治理脚本 `deploy/mysql/init/04-index-governance.sql` 可重复执行，会自动补齐联合索引并清理被前缀覆盖的旧单列索引，已有部署升级时执行：

```bash
docker exec -i pinmall-mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" --default-character-set=utf8mb4 pinmall' < deploy/mysql/init/04-index-governance.sql
```

### 方式二：本地开发

#### 1. 初始化数据库

```sql
CREATE DATABASE pinmall DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

```powershell
mysql -uroot -p pinmall -e "source deploy/mysql/init/01-schema.sql"
mysql -uroot -p pinmall -e "source deploy/mysql/init/02-seed.sql"
mysql -uroot -p pinmall -e "source deploy/mysql/init/03-seckill.sql"
```

#### 2. 配置连接

`pinmall-server/src/main/resources/application.yml` 支持环境变量覆盖，未设置时使用本地默认值：

| 变量 | 说明 | 默认值 |
|---|---|---|
| `DB_URL` | JDBC 地址 | `jdbc:mysql://localhost:3306/pinmall...` |
| `DB_USERNAME` / `DB_PASSWORD` | 数据库账号 | `root` / `123456` |
| `REDIS_HOST` / `REDIS_PORT` | Redis 地址 | `localhost` / `6379` |
| `REDIS_PASSWORD` | Redis 密码 | `123456` |
| `REDIS_DATABASE` | Redis 库序号 | `0` |
| `RABBITMQ_HOST` / `RABBITMQ_PORT` | RabbitMQ 地址 | `localhost` / `5672` |
| `RABBITMQ_USERNAME` / `RABBITMQ_PASSWORD` | RabbitMQ 账号 | `pinmall` / `123456` |
| `RABBITMQ_VHOST` | RabbitMQ 虚拟主机 | `/` |
| `SECKILL_MQ_ENABLED` | 秒杀异步模式开关 | `false`（本地默认同步） |
| `SECKILL_GLOBAL_RATE_LIMIT` | 秒杀下单接口全局限流（次/秒） | `100` |
| `JWT_SECRET` | JWT 密钥 | 内置开发密钥 |
| `JWT_EXPIRE_TIME` | JWT 有效期（毫秒） | `7200000` |
| `UPLOAD_DIR` | 上传目录 | `D:/Data/JAVA/pinmall/data/uploads` |
| `AFTER_SALE_DAYS` | 确认收货后的售后期限（天） | `7` |

> `.env` 只对 Docker Compose 生效，IDEA 或本地 `java -jar` 不会自动读取，需要在启动配置里单独设置环境变量。

秒杀模式说明：

- 本地源码默认同步模式，只需要 MySQL + Redis。
- 需要验证异步模式时，先启动 RabbitMQ，再设置：

```powershell
$env:SECKILL_MQ_ENABLED = "true"
$env:RABBITMQ_HOST = "localhost"
$env:RABBITMQ_PORT = "5672"
$env:RABBITMQ_USERNAME = "pinmall"
$env:RABBITMQ_PASSWORD = "你的密码"
```

#### 3. 启动后端

```powershell
mvn -DskipTests package
java -jar pinmall-server/target/pinmall-server-0.0.1-SNAPSHOT.jar
```

或在 IDE 中运行 `PinMallServerApplication`。后端默认端口 `8080`。

#### 4. 启动前端

```powershell
cd pinmall_web
npm install
npm run dev
```

前端默认端口 `5173`，开发服务器已将 `/api`、`/uploads` 代理到 `http://localhost:8080`。

### 构建

```powershell
# 后端
mvn -DskipTests package

# 前端
cd pinmall_web
npm run build
```

## 文档

- 接口定义：`docs/pinmall-api.openapi.json`（OpenAPI 3.0.1），可导入 Apifox、Postman 或 Swagger UI 调试。
- 压测基线与性能证据：`docs/loadtest-baseline.md`，包含测试环境与数据规模、连接池 / Tomcat 对比实验、3Mbps 带宽瓶颈分析，以及索引治理前后 `EXPLAIN` 对比证据（配套脚本位于 `deploy/mysql/loadtest/index-evidence-*.sql`）。


鉴权方式：登录后携带请求头

```
Authorization: Bearer <token>
```

## 测试

### 后端自动化测试

```powershell
mvn -pl pinmall-server -am test
```

- 单元测试覆盖运费规则、优惠券抵扣、退款金额分摊、秒杀幂等 / 限流 / Redis 兜底、MQ 有限重试与补偿、分类父级校验、上传文件头魔数校验、认证日志脱敏、死信队列与库存对账指标、JWT 解析与 traceId 过滤。
- 集成测试使用 Testcontainers 启动 Redis：`CacheClientIntegrationTest` 验证缓存读写、空值防穿透与互斥重建，`SeckillStockServiceIntegrationTest` 验证 Lua 原子预扣、每人限购与回滚释放资格；本机未启动 Docker 时自动跳过。
- GitHub Actions CI：`.github/workflows/ci.yml` 在 push / pull request 时自动执行后端 `mvn -B -ntp test` 与前端 `npm ci && npm run build`。

### 回归脚本

`scripts/` 下提供本地回归脚本：

| 脚本 | 作用 | 是否写数据 |
|---|---|---|
| `smoke.ps1` | 三端 48 个只读接口冒烟 | 否 |
| `regression.ps1` | 加购→下单→支付→发货→收货→评价、退款、取消订单 | 是 |
| `concurrency.ps1` | 库存并发扣减、重复领券、重复退款、重复支付 | 是 |
| `seckill-concurrency.ps1` | 秒杀同一用户重复抢购、多用户并发防超卖、Redis / DB / 订单三方一致性 | 是 |

本地后端（8080）：

```powershell
powershell -ExecutionPolicy Bypass -File scripts/smoke.ps1
```

Docker Compose 部署（Nginx 80）：

```powershell
powershell -ExecutionPolicy Bypass -File scripts/smoke.ps1 -Base http://localhost/api
powershell -ExecutionPolicy Bypass -File scripts/regression.ps1 -Base http://localhost/api
```

> `regression.ps1` 会在余额低于 20000 时自动充值后再下单，全新初始化的数据库可直接运行。
> `concurrency.ps1` 的库存用例直连数据库，Docker 环境需传 `-DbPort 3307 -DbPass <数据库密码>`。

默认测试账号：

| 角色 | 手机号 | 密码 |
|---|---|---|
| 买家 | 13900000001 | 123456 |
| 商家 | 13900000003 | 123456 |
| 管理员 | 13900000009 | 123456 |

> 以上为种子数据的初始账号，仅用于本地或首次初始化。部署到公网后请立即修改默认密码，实际密码不要写入仓库文档。

### 压测脚本

`scripts/load-test.jmx` 与 `scripts/load-test.ps1` 覆盖登录、分类树、商品列表、商品详情这条买家高频读链路，只读不写数据。脚本会从商品列表中随机选择商品 ID，避免所有详情请求命中同一个缓存 key。需要 JMeter 5.5+ 并已加入 PATH。

本地后端：

```powershell
powershell -ExecutionPolicy Bypass -File scripts/load-test.ps1 `
  -TargetHost 127.0.0.1 -Port 8080 -Users 20 -Duration 60
```

Docker Compose 部署：

```powershell
powershell -ExecutionPolicy Bypass -File scripts/load-test.ps1 `
  -TargetHost 1.12.228.198 -Port 80 -Users 20 -Duration 60
```

报告生成在 `scripts/load-test-report/index.html`，原始结果在 `scripts/load-test-result.jtl`。可通过 `-Ramp`、`-ThinkTime`、`-ThinkJitter`、`-Phone`、`-Password` 调整爬坡时间、思考时间与随机抖动范围、测试账号；把 `-ThinkTime 10 -ThinkJitter 0` 组合使用可做固定思考时间的极限吞吐测试。排查 401 时可加 `-DebugRaw`，生成包含请求头和响应体的 `scripts/load-test-debug.xml`。

> 公网压测的响应时间包含网络往返，适合观察趋势，不适合当作纯后端性能数据；建议只用测试账号，不要使用真实用户密码。

### 性能验证

在 4 核 4G、3Mbps 公网带宽的单机环境上，对买家读链路分别做 20 / 50 / 100 并发、持续 60 秒的阶梯压测：

| 并发 | 请求数 | QPS | 平均 | P95 | P99 | 错误率 | 下行带宽 |
|---:|---:|---:|---:|---:|---:|---:|---:|
| 20 | 5210 | 87.3 | 17.9ms | 30ms | 75ms | 0% | 110 KB/s |
| 50 | 13106 | 219.7 | 18.8ms | 41ms | 118ms | 0% | 276 KB/s |
| 100 | 14582 | 219.3 | 191.5ms | 748ms | 2009ms | 0.07% | 276 KB/s |

结论：

- 20 → 50 并发近似线性扩展，P95 保持在 50ms 以内；
- 50 → 100 并发 QPS 稳定在约 220，P95 升至约 750ms，少量请求出现读超时；
- 50 和 100 并发的下行带宽都约为 276 KB/s（约 2.2Mbps），判断 3Mbps 公网带宽是当前主要瓶颈；
- 优化前后 100 并发对比：优化前 233.9 QPS / P95 762ms / 15 次超时，优化后 219.3 QPS / P95 748ms / 10 次超时；
- 用户鉴权 Redis 缓存已接入；公网环境下优化前后 QPS 基本持平，说明瓶颈在 3Mbps 带宽而非数据库；
- 连接池在本地复测时发现 `spring.datasource.type` 未指定，实际回落到 HikariCP 默认 10 连接，`druid.max-active` 从未生效；显式指定 Druid 后本地 100 并发 P95 由 92ms 降至 51ms，详见 `docs/loadtest-baseline.md`。

## 可观测性

- 健康检查：`GET /actuator/health`
- Prometheus 指标：`GET /actuator/prometheus`
- 请求链路：每个请求自动生成 `X-Request-Id`，日志格式中输出 `traceId`；秒杀 MQ 消费日志使用 `mq-<requestId>` 延续链路。
- 业务指标：
  - `pinmall_cache_operations_total`：缓存 get / set / delete 结果，可按 `op`、`result` 聚合命中率。
  - `pinmall_seckill_requests_total`：秒杀请求结果（accepted、rate_limited、sold_out、system_error 等）。
  - `pinmall_seckill_retry_total`：秒杀消费重试结果（`requeued` 已投递延迟重试、`publish_failed` 重投失败、`exhausted` 重试耗尽）。
  - `pinmall_seckill_dlq_messages`：秒杀死信队列当前积压消息数（每 30 秒采样）。
  - `pinmall_seckill_stock_mismatch`：最近一次对账发现不一致的秒杀 SKU 数量。
  - `http_server_requests_*`：HTTP QPS、P95、5xx 比例。
  - `jvm_memory_used_bytes` / `jvm_memory_max_bytes`：JVM 堆内存使用情况。
- 告警规则：`deploy/monitoring/alerts.yml`，随 Prometheus 启动自动加载，覆盖服务宕机、HTTP 5xx 比例、P95 延迟、秒杀系统错误占比、重试耗尽 / 重投失败、死信队列积压、库存对账不一致、JVM 堆内存与缓存命中率。
- 监控栈为可选 profile，Prometheus 与 Grafana 仅绑定 `127.0.0.1`：

```powershell
docker compose --profile monitoring up -d
```

- Prometheus：`http://127.0.0.1:9090`（`/alerts` 查看告警规则与触发状态）
- Grafana：`http://127.0.0.1:3000`，默认看板「PinMall 业务与性能概览」（10 个面板：HTTP QPS / P95 / 5xx、缓存命中率、秒杀请求结果、JVM 堆内存使用率、秒杀重试结果、秒杀系统错误占比、死信队列深度、库存对账不一致 SKU 数），账号密码见 `.env` 中的 `GRAFANA_ADMIN_USER` / `GRAFANA_ADMIN_PASSWORD`

## 说明

- 项目采用前后端分离，前端三端共用一套工程，通过路由与角色区分入口。
- Redis 缓存 key 统一使用 `pinmall:cache:` 前缀，秒杀库存与结果使用 `pinmall:seckill:` 前缀。
- 用户鉴权信息缓存 key 为 `pinmall:cache:user:auth:{userId}`，TTL 5 分钟；管理端冻结 / 解冻、买家开店升级时会主动失效，Redis 不可用时降级查库，不影响冻结生效。
- Druid 连接池需显式配置 `spring.datasource.type` 才会生效，当前使用 druid-spring-boot-starter 1.2.23（修复旧版反复打印 `discard long time none received connection` 日志的问题），`max-active` 为 50；Tomcat 已开启 MBean 注册，可在 Prometheus 中查看线程与连接指标；公网 3Mbps 带宽仍是部署环境的主要瓶颈。索引治理前后 `EXPLAIN` 对比证据见 `docs/loadtest-baseline.md` 第十一节。
- 秒杀默认支持同步 / 异步两种模式：本地默认同步，Docker Compose 默认异步（RabbitMQ）；RabbitMQ 连接超时设为 2 秒，避免消息中间件故障时请求长时间阻塞耗尽 Web 线程。
- 拼团订单支付成功后先进入“待成团”状态，满员后自动转为“待发货”；未成团会取消订单并退款。
- 买家发起支付时若订单已超过待付款时限（15 分钟），支付接口会立即关闭该订单并释放预占库存、回补秒杀库存与购买资格、退还优惠券，同时返回支付超时提示；定时任务仍会每分钟兜底扫描超时未支付订单。
- 商品按 SPU 设置包邮或固定运费，运费计入订单实付金额；秒杀、拼团订单同样适用。
- 秒杀订单取消或退款后会回补库存并释放该用户的抢购资格：活动进行中回补秒杀库存，活动结束后回补普通 SKU 库存。
- 售后退款分为仅退款与退货退款：待发货 / 待成团订单支持仅退款（整单退回实付金额）；待收货 / 已完成订单支持退货退款，按订单明细选择退货商品与数量并按实付比例分摊退款金额；商家同意退货后买家填写退货物流，商家确认收货后完成退款。
- 售后期从订单确认收货时间（`orders.completed_at`，手动与自动确认收货均会写入，历史数据缺失时回退用下单时间）起算，默认 7 天（`app.order.after-sale-days` / 环境变量 `AFTER_SALE_DAYS`）；已完成订单超过售后期限后后端拒绝新的退货退款申请，详情页隐藏申请入口并展示售后期限；待发货、待成团、待收货订单不受此期限限制，已提交的退款申请也不受影响。
- 日志脱敏：注册、登录、验证码、修改密码与重置密码日志不记录明文密码、验证码与重置令牌，手机号统一脱敏展示，避免凭据进入日志。
- 资源归属校验：收货地址、购物车条目的修改 / 勾选 / 删除以及团长取消拼团均按当前登录用户校验归属，越权操作会被拒绝（购物车返回 3001 / 3003 / 3004，地址返回 1101，非团长取消拼团返回 403）。
- 结算预览与提交订单均校验所选优惠券状态：已使用返回 4005、已过期返回 4007（含已领取但券有效期已过、定时任务尚未标记为过期的情况），不会出现服务端异常；退款申请提交后会向商家推送站内通知。
- 分类管理仅支持两级：新增分类 `parentId=0` 创建一级分类，`parentId>0` 时父分类必须存在且为一级分类；父分类不存在返回业务码 2201，在二级分类下继续新增返回 400。
- 秒杀每人限购固定 1 件：下单链路按「用户 + 秒杀 SKU」去重，同一用户同一规格只能抢 1 件，商家端不提供限购份数配置。
- 秒杀库存在活动创建 / 启用时从普通 SKU 库存中划走，两套库存相互独立，避免活动期间普通售卖抢占导致「抢到却下单失败」；秒杀订单支付时不会再次扣减普通 SKU 库存；停用、编辑或活动结束时会归还未售出的部分。
- 商家删除秒杀活动为逻辑删除（`seckill_activity.deleted_flag`）：仅已停用的活动可删除，删除后商家端与买家端都不再展示，但活动与秒杀商品记录保留，保证历史订单退款时仍能回补普通 SKU 库存；关联成功订单均已取消 / 关闭或已完成且超过售后期限，且活动结束超过 `app.seckill.purge-retention-days`（默认 30 天）后由定时任务物理清理。
- 秒杀活动物理清理会复用售后期限：已过售后期限的秒杀订单不再阻止已删除活动清理，避免卖过货的已删除活动无限期保留在库中。
- Docker Compose 中 MySQL、Redis、RabbitMQ 端口只绑定 `127.0.0.1`，仅宿主机可访问，不暴露到局域网或公网。
- 金额字段统一使用 `BigDecimal`，下单、扣库存、拼团、退款等写操作均在事务内完成。
- 生产部署由 Nginx 托管前端静态资源，并反向代理 `/api`、`/uploads` 到后端。

### 前端界面与交互修复

- 路由切换滚动复位：路由配置增加 `scrollBehavior`，切页回到页面顶部，浏览器前进 / 后退时保留历史滚动位置。
- 购物车分组数量：店铺分组右侧改为展示商品总件数（同一 SKU 数量累加），不再按条目数显示。
- 领券中心：领券成功后本地同步扣减剩余可领数量并更新卡片为已领取状态，`共 N 张可领`即时刷新。
- 结算页优惠券失效处理：提交订单遇到 `4005 优惠券已使用` 或 `4007 优惠券已过期` 时自动清空已选优惠券、刷新可选券列表与金额预览，避免反复提交失败。
- 1440px 界面适配：商家商品详情抽屉加宽至 720px（SKU 表格操作列不再裁切）；管理端秒杀看板收窄列宽、优惠券领取记录弹窗加宽至 760px，均无横向滚动。
- 商家新建拼团：活动开始时间默认当前时间并支持立即开始，前端校验与后端规则保持一致。
- 商家拼团停用确认：文案明确说明进行中的团会失败、订单自动取消并将已支付金额原路退回买家余额。
- 管理端店铺管理：统计文案由「共 N 家店铺」调整为「共 N 条记录」，与列表包含待审核 / 已拒绝申请的展示口径一致。
