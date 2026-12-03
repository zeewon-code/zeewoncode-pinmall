# 拼汇商城 PinMall

一个前后端分离的三端电商项目，包含买家端、商家端与平台管理端，覆盖商品、交易、营销、售后与消息通知等核心链路。

## 技术栈

**后端**

- Java 21 + Spring Boot 3.3.4
- Spring Security + JWT
- MyBatis + PageHelper
- MySQL 8 + Redis
- Maven 多模块

**前端**

- Vue 3 + Vite
- Vue Router + Pinia
- Element Plus
- Axios

## 功能特性

### 买家端（`/`）

- 注册、登录、忘记密码
- 商品分类、商品列表、商品详情（SPU / SKU）
- 购物车、确认订单、订单支付
- 订单列表 / 详情、物流轨迹、确认收货
- 退款 / 售后、评价与待评价
- 优惠券领取与我的优惠券
- 拼团：开团、参团、我的拼团
- 商品收藏、收货地址、消息中心、个人中心

### 商家端（`/merchant`）

- 商家入驻、店铺信息与营业状态
- 经营看板：销售额、订单、待发货、低库存
- 商品管理：发布 / 编辑 / 上下架 / SKU 与库存
- 订单管理、发货与物流
- 退款审核、拼团管理、评价管理

### 管理端（`/admin`）

- 平台看板与退款运营看板
- 用户管理、店铺管理、分类管理
- 商品监督、订单与退款监管
- 拼团监控、优惠券管理、评价监管

### 平台能力

- Redis 缓存：分类树、首页商品列表、商品详情
- 定时任务：订单支付超时、拼团过期、优惠券过期提醒、自动确认收货、物流轨迹
- 本地文件上传与静态资源访问
- 统一响应结构、全局异常处理、参数校验
- 余额账户与流水（支付、退款、充值）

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
│       ├── cache         # Redis 缓存
│       ├── config        # 配置
│       ├── mapper        # MyBatis Mapper
│       ├── security      # Spring Security + JWT
│       ├── support       # 共享业务支撑
│       └── task          # 定时任务
├── pinmall_web           # Vue 3 前端工程
│   ├── Dockerfile        # 前端镜像
│   ├── nginx.conf        # 生产环境 Nginx 配置
│   └── src
│       ├── api           # 接口封装（admin / merchant 及公共接口）
│       ├── views         # 页面（admin / merchant / buyer）
│       ├── layouts       # 三端布局
│       ├── router        # 路由
│       ├── stores        # Pinia 状态
│       └── utils         # 请求封装与工具
├── deploy                # 部署资源（MySQL 初始化脚本）
├── docs                  # OpenAPI 接口文档
├── scripts               # 接口测试脚本
├── docker-compose.yml    # 一键启动 MySQL / Redis / 后端 / 前端
├── .env.example          # 环境变量模板
└── data/uploads          # 本地上传文件目录（运行时生成，不纳入版本控制）
```

## 快速开始

### 环境要求

- Docker 方式：Docker Desktop（包含 Docker Compose）
- 本地方式：JDK 21、Maven 3.9+、Node.js 20+（推荐 22）、MySQL 8、Redis 6+

### 方式一：Docker Compose（推荐）

1. 准备环境变量

```powershell
Copy-Item .env.example .env
```

按需修改 `.env` 中的数据库密码、Redis 密码、端口等。`.env` 已被 `.gitignore` 忽略，不会提交。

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

4. 查看状态与日志

```powershell
docker compose ps
docker compose logs -f server
```

5. 停止与重置

```powershell
docker compose down       # 停止，保留数据
docker compose down -v    # 停止并删除数据库、Redis 与上传数据卷
```

> 修改初始化 SQL 后需要 `docker compose down -v` 再启动，初始化脚本只在数据卷为空时执行。

### 方式二：本地开发

#### 1. 初始化数据库

```sql
CREATE DATABASE pinmall DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

```powershell
mysql -uroot -p pinmall -e "source deploy/mysql/init/01-schema.sql"
mysql -uroot -p pinmall -e "source deploy/mysql/init/02-seed.sql"
```

#### 2. 配置连接

`pinmall-server/src/main/resources/application.yml` 支持环境变量覆盖，未设置时使用本地默认值：

| 变量 | 说明 | 默认值 |
|---|---|---|
| `DB_URL` | JDBC 地址 | `jdbc:mysql://localhost:3306/pinmall...` |
| `DB_USERNAME` / `DB_PASSWORD` | 数据库账号 | `root` / `123456` |
| `REDIS_HOST` / `REDIS_PORT` | Redis 地址 | `localhost` / `6379` |
| `REDIS_PASSWORD` | Redis 密码 | `123456` |
| `JWT_SECRET` | JWT 密钥 | 内置开发密钥 |
| `UPLOAD_DIR` | 上传目录 | `D:/Data/JAVA/pinmall/data/uploads` |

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

## 接口文档

接口定义见 `docs/pinmall-api.openapi.json`（OpenAPI 3.0.1），可导入 Apifox、Postman 或 Swagger UI 调试。

鉴权方式：登录后携带请求头

```
Authorization: Bearer <token>
```

## 测试脚本

`scripts/` 下提供本地回归脚本：

| 脚本 | 作用 | 是否写数据 |
|---|---|---|
| `smoke.ps1` | 三端 48 个只读接口冒烟 | 否 |
| `regression.ps1` | 加购→下单→支付→发货→收货→评价、退款、取消订单 | 是 |
| `concurrency.ps1` | 库存并发扣减、重复领券、重复退款、重复支付 | 是 |

本地后端（8080）：

```powershell
powershell -ExecutionPolicy Bypass -File scripts/smoke.ps1
```

Docker Compose 部署（Nginx 80）：

```powershell
powershell -ExecutionPolicy Bypass -File scripts/smoke.ps1 -Base http://localhost/api
```

默认测试账号：

| 角色 | 手机号 | 密码 |
|---|---|---|
| 买家 | 13900000001 | 123456 |
| 商家 | 13923514689 | 123456 |
| 管理员 | 13900000009 | 123456 |

## 说明

- 项目采用前后端分离，前端三端共用一套工程，通过路由与角色区分入口。
- Redis 缓存 key 统一使用 `pinmall:cache:` 前缀。
- 金额字段统一使用 `BigDecimal`，下单、扣库存、拼团、退款等写操作均在事务内完成。
- 生产部署由 Nginx 托管前端静态资源，并反向代理 `/api` 与 `/uploads` 到后端。
