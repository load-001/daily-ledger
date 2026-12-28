# Daily Ledger 测试报告

- 日期：2026-12-28
- 基线：main 分支 + v1.1 管理员模块（本轮）
- 运行环境：JDK 21、Maven 3.10、MySQL 8.0（本地 docker 3307）、Redis 7；CI 为 ubuntu-latest + MySQL 8 + Redis 7 service containers
- 运行命令：`cd daily-ledger && mvn -B verify`
- 结果：**Tests run: 83, Failures: 0, Errors: 0, Skipped: 0 → BUILD SUCCESS**；`mvn -B verify` → `All coverage checks have been met.`

> 本文档当前记录 v1.1（83 个用例 / 96.0% 行覆盖）；v1.1 管理员模块测试见第 7 节。

## 1. 测试策略

一个后端小项目，测试重点放在**业务规则与安全边界**，不做为了覆盖率而写 getter 的测试。

| 层次 | 用什么 | 测什么 |
|---|---|---|
| 参数校验（无 Spring） | JUnit 5 + Jakarta Validator | `ExpenseCreateRequest` 的注解是否按边界生效 |
| 业务 + 数据库集成 | `@SpringBootTest` + 真实 MySQL / Redis，`@Transactional` 回滚数据库 | 汇总、分页、月报、预算、缓存失效、越权 |
| HTTP 层 | MockMvc + spring-security-test | 状态码、响应 JSON、错误格式、CSRF、Session cookie、限流 429 |
| Mockito 单测 | mock StringRedisTemplate / UserMapper | Redis 故障降级、限流计数边界、注册并发 409 |
| 浏览器 E2E（手工，未入库） | Puppeteer + 本机 Chrome | 登录、首页记一笔、筛选、编辑、删除、月报图、375px 无横向滚动 |

**隔离方式**

- MySQL：`@Transactional` 测试事务回滚（MockMvc 同线程加入测试事务）。
- Redis **不会被 @Transactional 回滚**：缓存类测试在 `@BeforeEach / @AfterEach` 显式 `evict`；认证测试用随机邮箱并 `@AfterEach` 删失败计数 key。
- 测试用户：900001 / 900002（越权）、910001（月报）、920001（预算）、940001（缓存）；不碰真实账号。
- CI 每次都是全新的 MySQL + Redis service container。

## 2. 测试用例清单（22 个类，83 个用例）

| 测试类 | 数 | 关注点 |
|---|---:|---|
| `DailyLedgerApplicationTests` | 1 | Spring 上下文能加载 |
| `ExpenseCreateRequestTest` | 6 | 金额 0 / 三位小数 / 缺分类 / 未来日期 / 201 字备注等校验 |
| `ExpenseServiceTest` | 4 | 系统分类、自己的分类可记；别人的私有分类 / 不存在分类被拒 |
| `TodaySummaryTest` | 2 | 今日汇总、软删除不计入、空日返回 0/[] |
| `ExpensePageQueryTest` | 4 | 按月倒序分页、跨月不混入、软删除排除、非法 month 400、按分类筛选 |
| `ExpenseIsolationTest` | 5 | A 读不到 / 改不动 / 删不掉 B 的流水；B 的汇总不含 A 的金额 |
| `ExpenseParamBindingTest` | 3 | categoryId=abc / page=abc → 400；正常 categoryId → 200 |
| `ExpenseCreateDeleteApiTest` | 1 | POST 201 创建 → DELETE 204 → 再删 404 |
| `ExceptionHandlerApiTest` | 5 | 参数校验 400、坏 JSON 400、405、404、`handleOther` 统一 500 |
| `AuthApiTest` | 7 | 重复邮箱 409、登录 200、错密码 401、第 6 次正确密码也 429、成功清零、/me 401/200、logout 204 |
| `AuthMiscApiTest` | 2 | /api/auth/csrf 返回 token；不填 displayName 用邮箱前缀 |
| `AuthSessionFlowTest` | 2 | 真实登录 cookie → /me → logout → 旧 cookie 401；两个用户的 session 互不影响 |
| `BudgetServiceTest` | 6 | 未设置返回 null、重复设置只一行、存当月 1 日、用户隔离、非法/null 月份 400 |
| `BudgetReportApiTest` | 2 | 预算 PUT+GET 的 Controller 路径、月报 Controller 路径 |
| `ReportServiceTest` | 6 | 月报总额/占比/环比/日均/趋势/最大支出日；空月；并列取最早；预算为 0 分母不炸；当月趋势止于今天；未来月 400 |
| `CacheBehaviorTest` | 4 | 命中缓存、create 后失效、update 跨两个日期失效、create 改月报缓存、budget 改月报缓存 |
| `SummaryCacheTest` | 4 | Redis 抛异常读返回 empty、坏 JSON 兼容、写/删不抛、key 与 10 分钟 TTL |
| `LoginAttemptGuardTest` | 5 | 阈值 4 不拦 5 拦、Redis 挂则放行、仅第 1 次失败设 TTL、成功删 key、故障不抛 |
| `AuthServiceUnitTest` | 1 | 查重后 INSERT 撞唯一键 → 409 而不是 500 |
| `CategoryApiTest` | 1 | 系统分类 + 自己的分类，排序，别人的私有分类不出现 |
| `AdminApiTest` | 9 | 管理员权限矩阵、列表不泄密、禁用/启用 + 审计、不能禁自己/最后管理员、禁用用户登录 403、注册不能自封 ADMIN |
| `AdminBootstrapTest` | 3 | ADMIN_EMAIL/ADMIN_PASSWORD 创建管理员；无变量不动；已有 USER 不自动提升 |
| **合计** | **83** | |

## 3. 覆盖率（JaCoCo 0.8.11）

`mvn -B verify` 生成 `daily-ledger/target/site/jacoco/index.html`。

| 指标 | Covered / Total | 覆盖率 |
|---|---:|---:|
| **Line（行）** | 528 / 550 | **96.0%** |
| Method | 207 / 250 | 82.8% |
| Instruction | 2779 / 4458 | 62.3% |
| Branch | 102 / 494 | 20.6% |

- **门禁**：`jacoco-maven-plugin` 的 `check` 绑定 `verify`，规则 **BUNDLE LINE COVEREDRATIO ≥ 0.80**；低于 80% 时 `mvn verify` 失败（曾实际看到 "All coverage checks have been met."）。
- 分支覆盖率很低主要因为 Lombok 生成的 `equals/hashCode`、record 的 generated 方法里有大量分支且没有被调用，不代表业务逻辑没测；不把 branch 当门禁。
- 按包的行覆盖：`exception` 100%、`dto` 100%、`vo` 100%、`controller` 98.6%、`config` 97.0%、`service` 97.0%、`auth` 92.9%、`domain` 82.5%。
- 主要未覆盖：`Budgets` 实体 7 行、`ExpenseService` 4 行、`ReportService` 3 行、`DailyLedgerApplication.main` 2 行、`AdminBootstrap` 2 行、`SpaController` 1 行、`AdminService` 1 行、`CurrentUser` 1、`DbUserDetailsService` 1。

## 4. PRD 验收标准 → 测试证据

| # | PRD 验收点 | 测试证据 | 状态 |
|---|---|---|---|
| 1 | 注册、登录、退出可用；重复邮箱、错误密码有明确提示 | `AuthApiTest`、`AuthSessionFlowTest`、`ExceptionHandlerApiTest` | ✅ 自动 |
| 2 | 用户 A 无法读取、修改、删除用户 B 的任何数据 | `ExpenseIsolationTest`（5 条） | ✅ 自动 |
| 3 | 记一笔后，今日汇总、月流水、月报数字一致 | `TodaySummaryTest`、`ReportServiceTest`、`ExpenseServiceTest` | 🟡 分层断言覆盖，缺少一条「同一笔从创建到月报」的串联用例 |
| 4 | 金额、日期、备注的非法输入被拒绝且不产生脏数据 | `ExpenseCreateRequestTest`、`ExpenseParamBindingTest`、`ExceptionHandlerApiTest` | ✅ 自动 |
| 5 | 编辑跨月日期后，旧月份和新月份统计都正确 | `CacheBehaviorTest.updateEvictsOldAndNewDateCaches` | 🟡 只断言了缓存失效，没有对「月报跨月数值」单独断言 |
| 6 | 删除后列表和统计都不再包含该笔 | `ExpensePageQueryTest.deletedExpensesAreExcludedFromTotal`、`TodaySummaryTest`、`ExpenseCreateDeleteApiTest` | ✅ 自动 |
| 7 | 预算设置/修改后，剩余和百分比正确；未设置预算不报错 | `BudgetServiceTest`、`ReportServiceTest`、`BudgetReportApiTest` | ✅ 自动 |
| 8 | 月报分类占比、每日趋势、环比、最大支出日与数据库聚合一致 | `ReportServiceTest`（手算数字断言） | ✅ 自动 |
| 9 | 375px 宽度下无横向滚动，记一笔和看月报可完成 | Puppeteer 手工 E2E（首页 / 流水 / 月报 scrollWidth == 375） | 🟡 人工验证，脚本未入库 |
| 10 | `mvn verify` 通过，GitHub Actions 绿色 | 本地 83 tests；GitHub Actions success | ✅ 自动 |
| 11 | 线上地址可访问，手机可完成全流程 | — | ❌ 尚未部署（已和用户确认后置） |

**统计**：7 条自动可证、2 条部分覆盖、1 条人工、1 条未做。

## 5. 缺陷记录（开发过程）

| ID | 现象 | 根因 | 修复 | 回归 |
|---|---|---|---|---|
| BUG-01 | 不传 month 的月度流水接口 500 | 算了默认值 `m`，后面仍写 `YearMonth.parse(month)` → NPE，`DateTimeParseException` 接不住 | `YearMonth.parse(m)` | `ExpensePageQueryTest`（非法 month 400）；缺省 month 的自动化用例仍缺 |
| BUG-02 | 写错 HTTP 方法返回 500 | `@ExceptionHandler(Exception.class)` 把 `HttpRequestMethodNotSupportedException` 也兜了；同样 404 会被吞 | 加 `handleMethod`（405）、`handleNotFound`（404）、`handleTypeMismatch`（400） | `ExceptionHandlerApiTest`、`ExpenseParamBindingTest` |
| BUG-03 | 登录 500，但 Redis 里已经有新 session | `(UserView) auth.getPrincipal()` —— principal 是 `LoginUser`，ClassCastException 发生在 `saveContext` 之后 | 用 `LoginUser` 的字段构造 `UserView` | `AuthApiTest.loginWithCorrectPasswordReturnsUser`、`AuthSessionFlowTest` |
| BUG-04 | 加分类筛选后 Spring 上下文起不来 | MyBatis 注解 SQL 用了 `<script>` 动态 SQL，SQL 里的 `<` 被当 XML 标签：SAXParseException → BuilderException → expensesMapper 创建失败 | `<script>` 内的 `<` 写成 `&lt;`（只改那两处，静态 SQL 不动） | 之后所有 `@SpringBootTest` 都加载该 mapper |
| BUG-05 | 给今日汇总加缓存后 `/api/expenses/today` 500 | `ExpenseService` 新增 `private SummaryCache cache` 没在构造器里赋值 → NPE | 改成 `final` + 构造器注入 | `CacheBehaviorTest`、`AuthApiTest` 之类调用链 |
| BUG-06 | 改月报字段后旧缓存反序列化出 null | `MonthlyReport` 加 `dailyTrend/maxDay` 后，Redis 旧 JSON 没有这些键，Jackson 解成 null | 清 `ledger:summary:monthly:*`；长期靠 TTL 或缓存版本 | 无自动回归（手工清缓存）；属已知风险 |
| BUG-07 | （测试工具坑）`AuthMiscApiTest.csrf...` 单跑绿、全量跑红：`headerName` 变成 `X-CSRF-TOKEN` | spring-security-test 的 `csrf()` 用反射把 CsrfFilter 的 `tokenRepository` 换成 `HttpSessionCsrfTokenRepository`，且活到上下文销毁 | 这条只断言 token/headerName 非空（生产仍是 CookieCsrfTokenRepository → `X-XSRF-TOKEN`） | 文档化；不是生产缺陷 |

### 测试有效性：手工变异验证

以下都是「临时改坏 → 跑单测 → 看它变红 → 还原」：

| 临时改坏 | 变红的测试 |
|---|---|
| `maxDayInRange` 的 `expense_date ASC` 改 `DESC` | `ReportServiceTest.maxDayTieTakesEarliestDate`: expected 2025-10-03 but was 2025-10-10 |
| 删 `ExpenseService.update` 新日期 `cache.evict` | `CacheBehaviorTest.updateEvictsOldAndNewDateCaches` |
| 删 `BudgetService.save` 的 `evictMonthly` | `CacheBehaviorTest.budgetSaveEvictsMonthlyCache` |
| 删 `securityContextRepository.saveContext(...)` | `AuthSessionFlowTest` 2 条：登录响应没有 SESSION cookie |
| 删 `isBlocked` 判断块 | `AuthApiTest.sixthAttemptIsBlockedEvenWithCorrectPassword`: expected 429 but was 200 |
| `SummaryCache.get` 的 catch 改成 rethrow | `SummaryCacheTest` 2 条 errors |

（变异为手工临时操作，改回后文件 SHA-256 一致，脚本没有入库。）

## 6. 已知测试缺口（下一步）

- 前端没有可重复的自动化测试（Puppeteer 只做过一次性 E2E）；可以考虑 Playwright。
- 缺少「一笔支出创建 → 今日 → 月报」串起来的用例，以及跨月编辑后月报数字的专项断言。
- `ExpensePageQueryTest` 没有直接覆盖「month 省略用当前月」的分支（BUG-01 的回归用例）。
- 没有并发/幂等场景测试：并发删除（`softDelete` 返回值被忽略）、重复提交记账。
- 没有性能测试（JMeter）和容量数据。
- 本地测试连开发库 3307，未引入 Testcontainers / 独立测试 schema。
- 分支覆盖率 20.6%，未单独评估。
- 管理员前端路由守卫（ADM-10）尚无自动化浏览器测试；登录/管理页面仍靠人工验收。

## 7. 管理员模块测试（v1.1，已实现）

实现：`AdminApiTest`（9 个集成用例）与 `AdminBootstrapTest`（3 个单测）已计入第 2 节的 83 个用例；其中 `AdminApiTest` 用 MockMvc + spring-security-test 的 `user(LoginUser)` 直接模拟不同角色。

| 编号 | 用例 | 结果 / 证据 |
|---|---|---|
| ADM-01 | 匿名 GET `/api/admin/overview` | 401 JSON `{"code":401,"message":"未登录"}` — `adminOverviewRequiresLoginAndAdminRole` ✅ |
| ADM-02 | 普通 USER 访问 `/api/admin/overview` | 403 JSON `{"code":403,"message":"无权限访问"}` — 同上 ✅ |
| ADM-03 | ADMIN 访问 overview | 200，userCount / enabledUserCount / expenseCount / totalExpense 都有 — 同上 ✅ |
| ADM-04 | ADMIN 查用户列表 | 关键词只命中目标；含 role / enabled / createdAt；不存在 passwordHash — `adminUserListFiltersByKeywordAndNeverExposesPasswordHash` ✅ |
| ADM-05 | 注册时带 `role:"ADMIN"` | 新用户仍是 USER，enabled=true — `registrationCannotSelfAssignAdminRole` ✅ |
| ADM-06 | 管理员 PATCH 自己 `enabled:false` | 400「不能禁用自己」，DB 仍启用 — `adminCannotDisableSelf` ✅ |
| ADM-07 | 管理员试图禁用最后一个启用中的 ADMIN | 400「不能禁用最后一个管理员」— `adminCannotDisableTheLastEnabledAdmin` ✅ |
| ADM-08 | 被禁用用户再次登录 | 403「账号已被禁用」— `disabledUserCannotLogin` ✅ |
| ADM-09 | 管理员禁用/启用用户 | 状态变化 + `admin_audit_log` 分别写 USER_DISABLE / USER_ENABLE，含 adminUserId、targetUserId — `adminCanDisableThenEnableUserAndAuditIsWritten` ✅ |
| ADM-10 | 匿名/USER 访问 `/admin` 页面 | 路由守卫是前端逻辑，**尚未自动化**；`npm run build` 通过，待人工浏览器验收 |
| ADM-11 | 管理员账号初始化 | 环境变量存在才创建；无变量不动；已有 USER 不自动提升 — `AdminBootstrapTest` 3 条 ✅ |
| ADM-12 | 管理员接口的 401/403 统一响应 | `adminOverviewRequiresLoginAndAdminRole` 断言了 code/message ✅ |

其他已加入的用例：
- `adminUserListRejectsBadPaging`：page=0 → 400
- `statusNeedsEnabledFieldAndUnknownUserIs404`：`{}` → 400 参数校验失败；不存在的用户 → 404「用户不存在」
- `AdminBootstrapTest`：创建管理员时邮箱会去空格转小写、密码哈希、role=ADMIN、enabled=true

**仍待人工验收**：管理员在浏览器看到「管理」入口 / 普通用户看不到、`/admin` 页面可以直接打开、禁用后当前已登录的旧 Session（最多 30 分钟自然过期）。这些都是 `AdminView.vue` + 路由守卫的 UI 层验证，后端权限已有自动断言。

## 8. 如何复现

```powershell
cd D:\cx332\Projects\daily-ledger\daily-ledger
docker compose up -d
mvn -B verify
# 报告：target/site/jacoco/index.html
```

CI：`.github/workflows/ci.yml` 在 push / PR 时起 MySQL 8 + Redis 7 service containers，先 Node 22 构建前端（`npm ci && npm run build`），再 `mvn -B verify`。
