# Daily Ledger / 日账

[![CI](https://github.com/load-001/daily-ledger/actions/workflows/ci.yml/badge.svg)](https://github.com/load-001/daily-ledger/actions/workflows/ci.yml)

一个面向个人的每日记账 Web 应用：**记一笔 → 看今天 → 看这个月花超了没**。界面是复古报纸版式——报头、双线栏、暖纸底色。

> 当前状态：本地完整可运行（Spring Boot + Vue 3 + MySQL + Redis + 测试 + CI）；**在线演示尚未部署**。

## 截图

![首页](docs/screenshots/home.png)

<details>
<summary>更多截图（登录 / 流水 / 月报 / 手机月报）</summary>

![登录](docs/screenshots/login.png)

![流水](docs/screenshots/expenses.png)

![月报](docs/screenshots/reports.png)

![手机月报](docs/screenshots/reports-mobile.png)

</details>

## 功能

- **账号**：邮箱注册 / 登录 / 退出；登录态存在 Redis Session（30 分钟）；CSRF 保护；登录失败 5 次锁定 5 分钟
- **支出**：记一笔（金额、分类、日期、备注）、编辑、软删除；月度流水支持分页与按分类筛选
- **今日**：今日总额、笔数、各分类小计
- **预算**：每个用户每月一条，可设置 / 修改 / 查询；剩余为负显示「已超支」
- **月报**：总支出、分类占比、每日趋势、预算使用率、环比、日均、最大支出日
- **分类**：8 个系统分类（餐饮 / 交通 / 购物 / 居住 / 娱乐 / 医疗 / 学习 / 其他），接口也会返回当前用户的分类
- **用户反馈（v1.2）**：登录用户可提交 `BUG / SUGGESTION / OTHER`；管理员可看分页列表、标记 READ / RESOLVED（审计 `FEEDBACK_HANDLE`）
- **管理台（v1.1）**：USER / ADMIN 角色；管理员看用户/反馈计数与每日使用时段图（**不显示金额**），搜索用户、启用/禁用、处理反馈；不能禁自己或最后一个 ADMIN；操作写 `admin_audit_log`；`/api/admin/**` 服务端 `hasRole("ADMIN")`，普通用户 403
- **页面**：登录、首页、流水、月报、反馈、管理台 6 个响应式页面（375px 无横向滚动），图表用 Chart.js
- **Swagger UI**：springdoc 自动生成 OpenAPI 文档（默认关闭，本地通过环境变量打开）

## 技术栈

| 层 | 技术 |
|---|---|
| 后端 | Java 21、Spring Boot 3.2.5、Spring Security（Session + Cookie CSRF）、MyBatis-Plus 3.5.5、MySQL 8、Redis 7、Flyway、Bean Validation、springdoc-openapi |
| 前端 | Vue 3（`<script setup>` SFC）、Vite 8、Vue Router 4、Bootstrap 5、Bootstrap Icons、Chart.js |
| 测试 | JUnit 5、Mockito、Spring MockMvc、JaCoCo 0.8.11 |
| 工程 | Maven、Docker Compose、GitHub Actions |

## 架构与关键设计

```mermaid
flowchart LR
    B["Vue 3 SPA"] -->|JSON / Cookie + CSRF| C["Spring MVC Controller"]
    C --> S["Service"]
    S --> M["MyBatis-Plus Mapper"]
    M --> DB[("MySQL 8")]
    S --> R[("Redis 7")]
    R --> SES["Spring Session（30 min）"]
    R --> CACHE["日 / 月汇总缓存（10 min）"]
    R --> RL["登录失败计数（5 min）"]
```

**Redis 的三种用途**

| 用途 | key 形态 | TTL | 什么时候失效 |
|---|---|---|---|
| 登录 Session（spring-session-data-redis） | `daily-ledger:session:sessions:*` | 30 分钟 | 退出 / 过期 |
| 今日汇总、月报缓存（Cache-Aside） | `ledger:summary:daily:{userId}:{date}`、`ledger:summary:monthly:{userId}:{yyyy-MM}` | 10 分钟 | 写流水 / 改日期 / 改预算时删除对应 key |
| 登录失败计数 | `ledger:auth:fail:{email}:{ip}` | 5 分钟（只在第 1 次失败时设置） | 成功登录清零 / 过期 |

**数据正确性**

- **数据隔离**：所有业务 SQL 都带 `user_id`；改 / 删把归属校验写进 `UPDATE ... WHERE id = ? AND user_id = ? AND deleted_at IS NULL`，影响 0 行统一回 404，不暴露「存在但不属于你」。
- **软删除**：只写 `deleted_at`；所有查询显式带 `deleted_at IS NULL`（没有用 @TableLogic，避免手写 SQL 漏过滤）。
- **金额**：DECIMAL(12,2) + Java BigDecimal；展示用 `BigDecimal.compareTo`，不用 double。
- **日期区间**：month → `[当月 1 日, 下月 1 日)` 左闭右开，让 `(user_id, expense_date)` 索引可用。
- **预算**：唯一键 `(user_id, budget_month)` + `ON DUPLICATE KEY UPDATE` 实现 upsert；月份统一存当月 1 日，并有 CHECK 约束兜底。
- **月报**：多条聚合 SQL 放在同一个 `@Transactional(readOnly = true)` 快照里；百分比、环比在 Java 用 BigDecimal 计算，分母为 0 / 上月为 0 / 未设预算都返回 `null`。
- **缓存**：Cache-Aside；写后删而不是更新；Redis 异常只记日志并回源，不影响主流程。
- **统一异常**：`GlobalExceptionHandler` 把所有错误收成 `{code, message, errors?}`；参数校验 400、未授权 401、越权 / 不存在 404、方法不支持 405。
- **登录限流**：先判 `isBlocked` 再调 `authenticate`，超限直接 429 + `Retry-After`，不给攻击者免费跑 BCrypt 的机会。

**几个有意的取舍**

- **Session + Redis，不用 JWT**：这是同源的单页应用，Session 足够，而且「退出立即失效」更好做；JWT 的续期 / 注销复杂度不划算。
- **手写 SQL，不开 MyBatis-Plus 分页插件**：JOIN 查询的 count 优化容易悄悄改错；分页自己算 offset 更透明。
- **手写缓存，不用 Spring Cache**：限流要 `INCR` 的原子自增，一次流水改动要失效旧 / 新日期和旧 / 新月四个 key，而且缓存失败必须降级——这些都超出注解的能力。
- **Vue 3 SFC，不加 TypeScript / Pinia**：页面规模不大，收益抵不过成本。

## 快速开始

### 前置条件

- JDK 21、Maven 3.9+
- Docker Desktop（`daily-ledger/docker-compose.yml` 会起 MySQL 8 和 Redis 7）
- Node.js 20.19+（或 22.12+）、npm

### 1. 启动 MySQL + Redis，配置环境变量

```powershell
cd daily-ledger
Copy-Item .env.example .env     # mac/Linux: cp .env.example .env；然后填上自己的密码
docker compose up -d            # ledger-mysql:3307 → 3306, ledger-redis:6379
```

### 2. 启动后端

```powershell
mvn spring-boot:run             # http://localhost:8080，Flyway 会自动建表并塞入分类
```

### 3. 启动前端（另开一个终端）

```powershell
cd frontend
npm install
npm run dev                     # http://localhost:5173，/api 代理到 8080
```

打开 **http://localhost:5173/**，先点「没有账号？去注册」即可开始。

### 单端口运行（演示推荐）

```powershell
cd frontend
npm run build
cd ..\daily-ledger
mvn -B clean verify
java -jar target\daily-ledger-0.0.1-SNAPSHOT.jar
```

打开 **http://localhost:8080/** —— Spring Boot 直接托管前端（SPA 路由已做转发）。如果 8080 被占用，可以加 `--server.port=8090`。

### Swagger UI

默认关闭；在 `daily-ledger/.env` 里设 `SPRINGDOC_ENABLED=true` 后重启，访问
[http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)。生产环境不要打开。

## 测试与质量

```powershell
cd daily-ledger
mvn -B verify
```

需要本地 MySQL / Redis 已启动（就是上一步的 docker compose 容器）。这条命令会跑完整测试、生成 JaCoCo 报告并执行覆盖率门禁：

- **91 个测试，23 个测试类**
- 行覆盖率 **96.2%**（632 / 657），JaCoCo 门禁 **LINE ≥ 80%**
- 报告：`target/site/jacoco/index.html`

| 测试内容 | 举例 |
|---|---|
| 参数校验 | 金额 0 / 超过上限 / 两位小数、未来日期 |
| 记账 / 汇总 / 分页 | 今日汇总、软删除、按月分页、分类筛选 |
| 越权隔离 | A 不能读 / 改 / 删 B 的流水，A 的汇总不含 B |
| 认证与会话 | 注册重复 409、登录 200、第 6 次失败（即使密码正确）429、cookie → /me → logout → 401 |
| 异常统一 | 400 / 404 / 405 / 500 的 body 形状 |
| 缓存 | 命中、写后失效、跨日期的两个 key、改预算后月报失效 |
| Redis 故障 | Mockito 模拟失败 → 读返回空、写/删不抛异常 |
| 管理员 / RBAC | 匿名 401、普通用户 403、ADMIN 200；列表不泄露 passwordHash；不能禁自己 / 最后一个 ADMIN；禁用后不能登录；审计记录 |
| 用户反馈 | 提交 201、默认 type、空内容 400、管理员筛选、READ→RESOLVED、审计 |

GitHub Actions（`.github/workflows/ci.yml`）在每次 push / PR 时起 MySQL 8 + Redis 7 服务容器，先 `npm ci && npm run build` 构建前端，再 `mvn -B verify`。

## 接口一览

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/auth/csrf` | 取 CSRF token（也设置 XSRF-TOKEN cookie） |
| POST | `/api/auth/register` | 注册 |
| POST | `/api/auth/login` | 登录（Session 写 Redis） |
| POST | `/api/auth/logout` | 退出（Spring Security） |
| GET | `/api/auth/me` | 当前登录用户 |
| GET | `/api/categories` | 分类列表（系统 + 自己的） |
| POST | `/api/expenses` | 记一笔 |
| GET | `/api/expenses/today` | 今日汇总 |
| GET | `/api/expenses?month=&categoryId=&page=&size=` | 月度流水，可分页、按分类筛选 |
| PUT | `/api/expenses/{id}` | 改一笔 |
| DELETE | `/api/expenses/{id}` | 软删除 |
| PUT | `/api/budgets/{month}` | 设置月度预算（重复设置覆盖） |
| GET | `/api/budgets/{month}` | 查询月度预算 |
| GET | `/api/reports/monthly?month=` | 月度报告 |
| POST | `/api/feedback` | 登录用户提交反馈（BUG / SUGGESTION / OTHER） |
| GET | `/api/admin/overview` | 管理员概览：用户/反馈计数 + 24 小时使用时段分布（不含金额，仅 ADMIN） |
| GET | `/api/admin/users?keyword=&page=&size=` | 管理员用户列表 / 搜索（仅 ADMIN） |
| PATCH | `/api/admin/users/{id}/status` | 启用 / 禁用用户（仅 ADMIN） |
| GET | `/api/admin/feedback?status=&page=&size=` | 管理员反馈列表（仅 ADMIN） |
| PATCH | `/api/admin/feedback/{id}` | 反馈标为 READ / RESOLVED（仅 ADMIN） |
| GET | `/api/admin/audit-logs?page=&size=` | 管理员操作审计日志（仅 ADMIN） |

除认证接口和静态资源外都需要登录；管理员接口 `/api/admin/**` 还要求 `ROLE_ADMIN`；写请求需要 CSRF token（`X-XSRF-TOKEN` 头）。

## 项目结构

```
.
├─ daily-ledger/                    # Spring Boot 后端（Maven 工程）
│  ├─ src/main/java/com/load/dailyledger/
│  │  ├─ controller/ service/ mapper/ domain/ dto/ vo/ auth/ config/ exception/
│  ├─ src/main/resources/
│  │  ├─ application.yaml
│  │  └─ db/migration/              # Flyway V1 ~ V4
│  └─ src/test/java/...             # 23 个测试类
├─ frontend/                        # Vue 3 + Vite 前端
│  └─ src/{api,components,router,utils,views}
├─ docs/                            # PRD / ADR / 线框图 / 截图
├─ .github/workflows/ci.yml         # GitHub Actions
└─ README.md
```

## 文档

- [产品需求（PRD）](docs/prd.md)
- [架构说明](docs/architecture.md)
- [部署手册（Render + TiDB + Redis Cloud）](docs/deployment.md)
- [测试报告](docs/test-report.md)
- [开发踩坑记录](docs/pitfalls.md)
- [架构决策记录 ADR-0001](docs/adr/0001-tech-stack.md)
- [管理员角色与最小 RBAC ADR-0002](docs/adr/0002-admin-rbac.md)
- [线框图说明](docs/wireframes/README.md)
- 截图：`docs/screenshots/`

## 已知限制 / 下一步

- **在线演示尚未部署**；部署配置（Dockerfile + render.yaml + application-prod.yml）已就绪，步骤见 [部署手册](docs/deployment.md)。
- 测试直接连本地开发库（mysql 3307）；CI 用独立 service container。还没有用 Testcontainers 做本地测试环境隔离。
- 没有做 JMeter 压测；性能相关只有索引设计与 EXPLAIN 分析。
- 量级定位是个人使用；没有人人高并发 / 多实例的部署。
- 分支覆盖率偏低（22.2%）主要受 Lombok 生成的 equals/hashCode 影响，覆盖门禁只看行覆盖率。
- **v1.1 管理员模块（已实现）**：ADMIN 角色、用户列表 / 启用禁用、审计日志；详见 [PRD 第 11 节](docs/prd.md) 与 [ADR-0002](docs/adr/0002-admin-rbac.md)。
- 管理员前端路由守卫（ADM-10）已做一次性 Puppeteer 浏览器验收，但没有入库存成自动化 E2E；已有后端权限测试与 `npm run build` 通过。

## License

[MIT](LICENSE)
