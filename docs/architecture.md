# Daily Ledger 架构说明

> 最后更新：2026-12-28。对应 main 分支；启动方式与接口列表见 [README](../README.md)。第 8 节是 v1.1 管理员模块（已实现）。

## 1. 总览

Daily Ledger 是**一个 Spring Boot 单体应用 + 一个 Vue 3 SPA**。后端提供 JSON API、Session 认证和业务规则，前端是 6 个页面（登录、首页、流水、月报、反馈、管理台）。

```
浏览器
  └─ Vue 3 SPA (Vite / Bootstrap 5 / Chart.js)
        │ fetch JSON，Cookie + X-XSRF-TOKEN
        ▼
Spring Boot 3.2.5 (Java 21)
  ├─ Spring Security 过滤器链：Session 恢复、CSRF、登录态 401
  ├─ Controller → Service → Mapper (MyBatis-Plus)
  ├─ GlobalExceptionHandler：统一错误响应
  └─ 静态资源 / SPA 路由
        │                                   │
        ▼                                   ▼
   MySQL 8 (Flyway V1~V3)              Redis 7
   4 张业务表                           Session / 汇总缓存 / 登录失败计数
```

开发时前端跑 Vite 5173，`vite.config.js` 把 `/api` 代理到 8080（浏览器眼里是同源，Cookie 正常）。
打包后（`npm run build` → `mvn -B clean verify`）前端文件被复制进 `target/classes/static`，由 Spring Boot 单端口托管；`SpaController` 把 `/`、`/login`、`/expenses`、`/reports` 转发给 `index.html`。

## 2. 后端模块

| 包 | 责任 |
|---|---|
| `controller/` | 只做 HTTP：参数绑定、`@Valid`、`CurrentUser.require`、调用 service；含 `SpaController` |
| `service/` | 业务规则：归属校验、聚合计算、缓存读写、登录限流、预算 upsert、月报组装 |
| `mapper/` | MyBatis 注解 SQL（聚合、分页、条件更新）；普通 CRUD 走 BaseMapper |
| `domain/` | 4 张表的实体（`Users / Categories / Expenses / Budgets`） |
| `dto/` | 入参：`ExpenseCreateRequest` `BudgetSaveRequest` `LoginForm` `RegisterForm` |
| `vo/` | 出参：`PageResult` `TodaySummary` `MonthlyReport` `ErrorResponse` 等 record |
| `auth/` | `LoginUser`（`UserDetails` + `Serializable`，存进 Redis Session）、`CurrentUser` |
| `config/` | `SecurityConfig`：Session、CSRF Cookie、白名单、401 JSON、logout |
| `exception/` | `GlobalExceptionHandler`：把异常收成 `{code, message, errors?}` |

依赖方向只有 Controller → Service → Mapper。**userId 一律来自 Session 里的 `LoginUser`，从不从请求体或 query 取**——这是整个数据隔离的前提。

> v1.1 已新增 `AdminController` / `AdminService` / `AdminAuditLog` 等，见第 8 节。

## 3. 请求链路

### 3.1 前端请求封装

`frontend/src/api/client.js` 里的 `api(path, options)`：

1. 非 GET 请求先确保有 CSRF token：`GET /api/auth/csrf` 的 JSON 里取 `token`（不是读 cookie 原始值），放进 `X-XSRF-TOKEN` 头；
2. `credentials: 'include'` 带上 `SESSION` cookie；
3. 响应 401 且当前不在 `/login` → `location.assign('/login')`；
4. 非 2xx 时抛 `data.message`，页面显示人话错误；204 直接返回 null。

前端路由有守卫：进入非 `/login` 页面前 `fetch('/api/auth/me')`，401 就回登录页。
（不加的话未登录打开 `/` 时 App 和首页组件会并发打 5 个 401 请求。）

### 3.2 后端一次请求

1. Spring Security 过滤器：从 `SESSION` cookie 对应的 Redis Session 恢复 `SecurityContext`（`HttpSessionSecurityContextRepository`）；
2. `CsrfFilter` 校验写请求的 `X-XSRF-TOKEN`（`CookieCsrfTokenRepository`）；
3. 鉴权：除白名单（认证接口、Swagger、SPA 页面 / 静态资源、`/actuator/health`）外都要登录，否则 `401 {"code":401,"message":"未登录"}`；
4. Controller 用 `CurrentUser.require(authentication)` 拿 `LoginUser`；参数靠 `@Valid` 校验；
5. Service 的 `ResponseStatusException` / 校验异常 / 未知异常 → `GlobalExceptionHandler` → `{code, message, errors?}`。

错误形状例子：

```json
{"code":404,"message":"流水不存在"}
{"code":400,"message":"参数校验失败","errors":["amount: 金额必须大于 0"]}
{"code":500,"message":"服务器内部错误"}
```

### 3.3 登录与退出

- 登录：`AuthController.login` → `AuthenticationManager.authenticate` → `DaoAuthenticationProvider` → `DbUserDetailsService.loadUserByUsername`（邮箱唯一查询）→ `BCryptPasswordEncoder.matches`。
- 成功后手写 `SecurityContext` 调 `securityContextRepository.saveContext(context, request, response)`；Session 由 `spring-session-data-redis` 落到 Redis。
- 登录前先查 `LoginAttemptGuard.isBlocked(email, ip)`：连续失败 5 次锁定 5 分钟（Redis key 只在第 1 次失败时设 TTL，固定窗口）；成功清零。**先判后验密码**，超限直接 429 + `Retry-After: 300`。
- 退出用 Spring Security `logout`：`POST /api/auth/logout` → 204、删 `SESSION` cookie、`invalidateHttpSession`，Redis 中的 session 被删除。
- 登录成功后没有显式 `changeSessionId()`（当前实现）；这是安全上可以继续改的点，记录在「已知债务」。

## 4. 数据模型

```mermaid
erDiagram
  USERS ||--o{ EXPENSES : "user_id（逻辑关联）"
  USERS ||--o{ BUDGETS : "user_id（逻辑关联）"
  CATEGORIES ||--o{ EXPENSES : "category_id（逻辑关联）"
  USERS ||--o{ CATEGORIES : "user_id；0 表示系统分类"
```

> 数据库层面**没有外键约束**，归属和一致性由 Service 的查询/校验保证；代价是可能出现孤儿行。这是有意的取舍（简单、迁移方便），写在“已知债务”里。

| 表 | 关键列 | 约束 / 索引 |
|---|---|---|
| `users` | email, password_hash, display_name | UNIQUE(email) |
| `categories` | user_id（0=系统）、name、icon、sort_order | UNIQUE(user_id,name)、INDEX(user_id) |
| `expenses` | user_id, category_id, amount DECIMAL(12,2), expense_date DATE, note, deleted_at | INDEX(user_id,expense_date)、INDEX(user_id,category_id,expense_date) |
| `budgets` | user_id, budget_month DATE（当月 1 日）, amount | UNIQUE(user_id,budget_month)、CHECK(DAY(budget_month)=1) |

- Flyway：`V1__init_schema.sql` 建表 + 7 个系统分类；`V2__budget_month_first_day.sql` 加月首日 CHECK；`V3__add_study_category.sql` 补「学习」(sort_order=70)。
- v1.1 的 `V4` 迁移已给 `users` 加 `role` / `enabled` 并建 `admin_audit_log`，见第 8 节。
- 金额用 `DECIMAL(12,2)` + Java `BigDecimal`，不用 double。
- 所有业务查询显式带 `user_id = #{userId}`；按 id 的读写一律同时校验 `user_id`，影响 0 行统一 404，不区分「不存在 / 不是你的 / 已删除」，避免资源枚举。
- 软删除：`expenses.deleted_at`；所有读 SQL 显式 `deleted_at IS NULL`（没有用 `@TableLogic`——手写 SQL 下注解管不到，显式写反而不会漏）。
- 日期区间用 `[当月 1 日, 下月 1 日)` 左闭右开，避免在索引列上套函数。
- 月度报告在 `@Transactional(readOnly = true)` 里发多条聚合查询，InnoDB 默认可重复读保证它们看同一快照。

## 5. Redis：三种用途 + 失效矩阵

| 用途 | key | TTL | 写入口 / 失效 |
|---|---|---|---|
| Spring Session | `daily-ledger:session:sessions:<id>` | 30 min（`spring.session.timeout`） | 登录写；logout / 过期删除 |
| 今日汇总缓存 | `ledger:summary:daily:{userId}:{yyyy-MM-dd}` | 10 min | create / update（旧、新日期）/ delete 后 `evict` |
| 月报缓存 | `ledger:summary:monthly:{userId}:{yyyy-MM}` | 10 min | 流水写操作（旧、新月）；`BudgetService.save` 后也删 |
| 登录失败计数 | `ledger:auth:fail:{email}:{ip}` | 5 min，仅第 1 次失败时设置 | 成功登录删除 / 过期 |

缓存实现（`SummaryCache`，StringRedisTemplate + Jackson JSON，不存 JDK 序列化）：

- **Cache-Aside**：读 miss 回源数据库后写回；写操作后**删缓存**而不是更新缓存。
- `get / put / evict` 全部 `try/catch`，Redis 挂了只是 warn 日志：读返回 `Optional.empty()` 交给调用方回源，写/删吞掉异常不影响业务。
- 旧缓存与新字段：给 `MonthlyReport` 加 `dailyTrend / maxDay` 后，旧的 JSON 没有这些键，反序列化出来是 `null`——需要清 `ledger:summary:monthly:*` 或给 key 加版本；靠 10 分钟 TTL 最坏兜底。这是缓存结构变更的典型坑。

## 6. 一致性与并发

- 记账：一次 `INSERT`；随后删该日 + 该月缓存。没有跨资源事务。
- 改一笔：先 `findView` 拿旧日期（缓存失效要用），`updateOwned(... WHERE id AND user_id AND deleted_at IS NULL)` 判 0 行 → 404；再 evict 旧日、新日、旧月、新月四个缓存 key。
- 删一笔：`findView` 确认存在 → `softDelete`；返回 0 行的并发竞态目前**没有**重新 404 检查（`softDelete` 的 int 被忽略），已在「已知债务」。
- 预算：`INSERT ... ON DUPLICATE KEY UPDATE` 靠唯一键原子 upsert，不用「先查后写」。
- `ReportService.monthly` 只读事务；其它 service 写操作大多是单条 SQL，直接依赖数据库原子性。
- 登录限流：`INCR` 原子自增；仅计数为 1 时 `EXPIRE`，所以是固定窗口而不是滑动窗口。
- 没有使用的方案/原因：JWT、Spring Cache、MyBatis-Plus 分页插件、@TableLogic、微服务、消息队列——都在 [ADR-0001](adr/0001-tech-stack.md) 里有记录。

## 7. 构建与交付

- 后端测试：`cd daily-ledger && mvn -B verify` → 91 个测试 + JaCoCo report + LINE ≥ 80% gate（当前 96.2%）。
- 前端：`cd frontend && npm install && npm run dev`（开发，5173 代理 8080）；`npm run build` 产出 `frontend/dist`。
- 打包：`maven-resources-plugin` 在 `process-resources` 把 `frontend/dist` 复制到 `target/classes/static` → `spring-boot:repackage` 打出 fat jar → `java -jar` 单端口 8080。
- CI（`.github/workflows/ci.yml`）：GitHub 托管 Ubuntu runner，MySQL 8 + Redis 7 service containers（通过 `DB_* / REDIS_*` 环境变量覆盖 `application.yaml` 的本地默认），先 Node 22 上 `npm ci && npm run build`，再 `mvn -B verify`。
- 部署：配置已准备（Render Free + TiDB Cloud Serverless + Redis Cloud Free）；线上部署尚未确认成功。

## 8. 管理员模块（v1.1，已实现）

> v1.1 已实现：`users.role/enabled`、`LoginUser` 的 `ROLE_ADMIN`、`SecurityConfig` 的 `/api/admin/**` 授权、`/admin` 页面、审计日志与管理台均已落地。

### 8.1 权限模型

- 角色只有两个：`USER`（默认）、`ADMIN`；注册永远得到 `USER`，注册请求体不接受 `role`。
- `users` 加 `role VARCHAR(16) NOT NULL DEFAULT 'USER'` 与 `enabled TINYINT(1) NOT NULL DEFAULT 1`（Flyway V4）。
- `LoginUser.getAuthorities()` 根据数据库 role 返回 `ROLE_USER` / `ROLE_ADMIN`；`LoginUser.isEnabled()` 读 `enabled`。
- 授权规则在 `SecurityConfig` 里，**放在 `anyRequest().authenticated()` 之前**：

  ```java
  requestMatchers("/api/admin/**").hasRole("ADMIN")
  ```

- 未登录 → 现有 `authenticationEntryPoint` 的 `401 {"code":401,"message":"未登录"}`；
- 已登录但非 ADMIN → `403`，`accessDeniedHandler` 返回 `{"code":403,"message":"无权限访问"}` JSON。
- 前端隐藏菜单 / 路由守卫只是交互体验，**最终授权在服务端**。

### 8.2 管理边界（最小权限）

- ADMIN 只能：看用户/反馈计数与 24 小时使用时段分布（**不含金额**）、按关键词查用户列表、启用/禁用用户、处理用户反馈。
- **默认不能读普通用户的流水明细**；管理员接口返回的是聚合数据 + 用户元数据，不复用 `Users` 实体（避免带出 `passwordHash`）。
- 不能禁用自己；不能禁用最后一个 ADMIN（抛 400）。
- 被禁用的用户不能再次登录（`isEnabled()` 为 false）；已有 Session 最长 30 分钟自然过期。「立即踢下线」要读写 Spring Session 的 principal index，列为后续增强。
- 所有管理员写操作写 `admin_audit_log`（admin_user_id、action、target_user_id、created_at、结果摘要），不记密码 / Session / 完整 token。

### 8.3 API（已实现）

| 方法 | 路径 | 权限 | 内容 |
|---|---|---|---|
| GET | `/api/admin/overview` | ADMIN | 用户数、启用用户数、反馈数、待处理反馈数；`activityByHour[24]` 使用时段（按 `expenses.created_at` 小时聚合）；**不返回金额或流水明细** |
| GET | `/api/admin/users?keyword=&page=&size=` | ADMIN | 用户列表（分页、关键词），返回 `AdminUserView`，不含 passwordHash |
| PATCH | `/api/admin/users/{id}/status` | ADMIN | 请求体 `{ "enabled": true/false }`，启用/禁用；校验「不能操作自己 / 最后一个管理员」 |
| GET | `/api/admin/audit-logs?page=&size=` | ADMIN | 管理员操作审计日志（v1.2，只读） |

实际新增 `AdminController`、`AdminService`、`AdminAuditLogMapper`、`AdminAuditLog`、`AdminUserView`、`AdminOverview`、`UserStatusRequest`、`AdminBootstrap`；用户列表分页复用 `PageResult`。

### 8.4 前端接点

- `/api/auth/me` 的 `UserView` 增加 `role` —— `App.vue` 的 `me` 才能判断是否显示「管理」入口。
- 新增 `/admin` 路由（懒加载），`meta.requiresAdmin`；路由守卫在 `me.role !== 'ADMIN'` 时回首页，不能只判断「登录了没」。
- 登录响应带 `role`：`ADMIN` 登录后直接跳 `/admin`；ADMIN 访问 `/`、`/feedback` 等用户页面也被守卫送回 `/admin`；管理台顶栏不再有「返回前台」。
- 页面：四个栏目（概览、用户管理、用户反馈、审计日志）；遇到 403 显示明确提示，不能卡死。

### 8.5 初始化管理员

- `AdminBootstrap`（ApplicationRunner）读取环境变量 `ADMIN_EMAIL` / `ADMIN_PASSWORD`：不存在才创建 `ADMIN`，密码用 BCrypt；**不把明文密码写进代码或迁移**。
- 未配置变量时不创建管理员；每次启动不重置已有账号的密码与角色，也不会把已存在的 USER 自动提升为 ADMIN。
- 生产上首登后应改密（后续可加）。

### 8.6 测试

权限相关测试（匿名 401 / USER 403 / ADMIN 200、列表不泄露 passwordHash、不能禁用自己或最后一个 ADMIN、审计有记录、被禁用用户登录失败）已实现：`AdminApiTest` 10 条 + `AdminBootstrapTest` 3 条 + `FeedbackApiTest` 7 条，见 [测试报告第 7 节](test-report.md)。

## 9. 已知债务 / 边界

1. 登录成功后没有 `request.changeSessionId()`，没做 session fixation 轮换。
2. `remove` 里 `softDelete` 的返回值被忽略：并发重复删除时第二次可能也返回 204（顺序重复删会 404）。
3. 没有物理外键，可能产生孤儿行；当前由业务查询保证一致。
4. 测试直接把本地开发库（3307）当测试库；CI 用独立容器。还没上 Testcontainers。
5. 分支覆盖率只有 22.2%（Lombok 生成 equals/hashCode 等造成）；只以 96.2% 行覆盖率作门禁。
6. 还没有前端自动化测试（做过 Puppeteer 手工端到端验证，脚本没入仓库）；没有 JMeter 压测数据。
7. PRD 有少量口径与实现不一致（密码最大长度、预算是否允许 0）；待统一。
8. 生产配置（Dockerfile、`application-prod.yml`、关闭 SQL 日志 / Swagger / actuator 详情、forward-headers、cookie Secure）已准备；线上部署尚未确认成功。

## 10. 相关文档

- [产品需求 PRD](prd.md)
- [测试报告](test-report.md)
- [开发踩坑记录](pitfalls.md)
- [技术选型 ADR-0001](adr/0001-tech-stack.md)
- [管理员角色与最小 RBAC ADR-0002](adr/0002-admin-rbac.md)
- [线框图说明](wireframes/README.md)
