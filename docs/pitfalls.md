# 开发踩坑记录

> 记录 Daily Ledger 在开发 / 验收 / 测试中真实遇到并解决过的问题。每条按「现象 → 根因 → 修复 → 可复用的教训」写；面试里挑 2–3 个讲，比背概念有内容。

## 1. 默认月份导致 500：catch 了具体异常，但 null 走的是另一条路

- **现象**：`GET /api/expenses`（不传 month）500。
- **根因**：已经算好 `String m = month == null ? ... : month`，后面却仍调用 `YearMonth.parse(month)`。`month` 为 null → `NullPointerException`，而 `catch (DateTimeParseException e)` 接不住。
- **修复**：改为 `YearMonth.parse(m)`。
- **教训**：catch 具体异常时，要问「null 和空串走哪条路」；500 先看后端堆栈第一行行号。对应缺陷 BUG-01。

## 2. @ExceptionHandler(Exception.class) 把 405 / 404 吃成了 500

- **现象**：把 GET 写成 POST、访问不存在的路径，都回 500 `{"code":500,"message":"服务器内部错误"}`。
- **根因**：全局兜底 `@ExceptionHandler(Exception.class)` 是超类，`HttpRequestMethodNotSupportedException`、`NoResourceFoundException` 也落到它手里。
- **修复**：补 `handleMethod`（405）、`handleNotFound`（404）、`handleTypeMismatch`（400）；覆盖 `MethodArgumentTypeMismatchException`，`categoryId=abc` / `page=abc` 也不再 500。
- **教训**：覆盖越广的 catch 越容易掩盖语义。要列出「哪些异常应该由谁处理」清单。对应 BUG-02。

## 3. 登录 500，但 Redis 里已经写进了 session

- **现象**：登录接口 500「服务器内部错误」，但看 Redis 已经有新 session，再带 cookie 调 `/api/auth/me` 甚至 200。
- **根因**：`login` 里 `saveContext(...)` 和 `onSuccess` 都执行了，最后 `return ResponseEntity.ok((UserView) auth.getPrincipal())` 强转 —— principal 是 `LoginUser`，不是 `UserView`，ClassCastException 在成功路径最后才抛。
- **修复**：`LoginUser user = (LoginUser) auth.getPrincipal(); return new UserView(user.id(), ...)`。
- **教训**：「已登录但 500」说明副作用已经发生；成功路径的最后一步也要测（AuthApiTest 的 login 200 用例就是为此）。对应 BUG-03。`LoginUser` 是安全主体，`UserView` 是响应 DTO，两者不要互相强转。

## 4. MyBatis 动态 SQL：`<script>` 里的 `<` 要写成 `&lt;`

- **现象**：为了按分类筛选加 `<if test="categoryId != null">`，启动了 `<script>`；启动 / 跑测试时 `expensesMapper` 创建失败：`BuilderException: Error creating document instance ... SAXParseException ... 元素内容必须由格式正确的字符数据或标记组成`，随后 ApplicationContext 加载失败、接口 500。
- **根因**：有 `<script>` 后整段 SQL 被当 XML 解析，`expense_date < #{endExclusive}` 的 `<` 成了非法标签。
- **修复**：两处动态 SQL 里的 `<` 改成 `&lt;`。**不要全局替换**——其它没有 `<script>` 的静态 SQL 里的 `<` 保持原样。
- **教训**：动态 SQL 是 XML；`<if>` 两个方法（分页 + count）都要加，条件要一致。对应 BUG-04。

## 5. 新加的 `cache` 字段没进构造器 → NPE

- **现象**：加完今日汇总缓存后，`/api/expenses/today` 500；某些写接口也有问题。
- **根因**：`private SummaryCache cache;` 既没有 `@Autowired` 也没在构造器参数里，Spring 不知道怎么注入 → null。
- **修复**：改为 `private final`，加入构造器参数并 `this.cache = cache;`。
- **教训**：字段注入与构造器注入两种方式不能混着忘；`final` 能把「忘了赋值」从运行时 NPE 提前到编译期。对应 BUG-05。

## 6. 改 DTO 字段后，Redis 里的旧 JSON 反序列化出 null

- **现象**：给 `MonthlyReport` record 加 `dailyTrend`、`maxDay` 后，本应看到数组 / 日期；却可能返回 null。
- **根因**：Redis 里 10 分钟 TTL 的旧 JSON 没这些键，Jackson 用规范构造器反序列化时传 null。
- **修复**：清 `ledger:summary:monthly:*`（本地可 `redis-cli --scan ...` 删除）。长期做法是缓存版本号 / 缩短 key TTL。
- **教训**：缓存里存了「有 schema 的对象」，改结构时要么清、要么升级 key，不用指望 TTL 兜底。对应 BUG-06。

## 7. 漏了 `/error` 的 permitAll，所有错误都被改写成 401

- **现象**：请求一个只支持 POST 的地址用 GET 访问，响应却是 401；从 Allow 头才看出其实是 405。
- **根因**：Spring Security 的 `anyRequest().authenticated()` 也拦 ERROR 分派：容器转发到 `/error` 时再走安全链，401 盖掉了原本的 404/405。
- **修复**：白名单加 `/error`。
- **教训**：Security 的「白名单」不仅是 API；错误分派和静态资源也要算。

## 8. `@Service abstract class`：Spring 静默不扫，登录 StackOverflowError

- **现象**：登录 500，堆栈是一个 `StackOverflowError`。
- **根因**：`DbUserDetailsService` 最初写成了 `public abstract class` 还标了 `@Service`；Spring 不会注册抽象类 → 没有 UserDetailsService → AuthenticationManager 的 parent 又指回自己，无限递归。
- **修复**：去掉 `abstract`。
- **教训**：注解标了不等于 bean 存在；看上下文里有没有它。错误类名（StackOverflowError）不代表「递归写错了」。

## 9. CSRF：cookie 的原始 token 不等于要放进 header 的 token

- **现象**：Postman 里复制 `XSRF-TOKEN` cookie 的原文塞进 `X-XSRF-TOKEN`，403；用 `GET /api/auth/csrf` 返回 JSON 里的 `token` 就成功。
- **根因**：Spring Security 6 默认 `XorCsrfTokenRequestAttributeHandler` 会返回 mask 过的 token（防 BREACH）；cookie 里是原始值，两者不能混用。
- **修复**：Postman 的 collection 脚本 `pm.collectionVariables.set('xsrf', pm.response.json().token)`，每次从响应拿。
- **教训**：CSRF 有「token 仓库」与「request handler」两层，别凭直觉读 cookie。

## 10. 测试里的隐藏状态

- `csrf()` 后处理器会**通过反射替换 CsrfFilter 的 tokenRepository** 为 `HttpSessionCsrfTokenRepository`（Spring Security test 的实现），这个改动活到整个测试上下文销毁。之后再请求 `/api/auth/csrf`，返回的 `headerName` 会从 `X-XSRF-TOKEN` 变成 `X-CSRF-TOKEN`——单独跑绿、全量跑红。修法是别写死 headerName（或单独建 context）。**这不是生产 bug**。
- 另一个：`MockHttpServletResponse.getContentAsString()` 默认用 ISO-8859-1 解码；返回 UTF-8 中文时变乱码，`assertEquals("餐饮", ...)` 挂。改用 `getContentAsString(StandardCharsets.UTF_8)`。
- 第三个：`@Transactional` **不会回滚 Redis**。缓存 / 限流 key 要在 `@BeforeEach/@AfterEach` 自己清；限流测试用随机邮箱避免上一次的计数干扰。

## 11. 数据与 SQL 上的几个小坑

- `BigDecimal.equals` 连 scale 一起比：`new BigDecimal("150.00").equals(new BigDecimal("150.0"))` 是 false；断言用 `compareTo(...) == 0`。
- 软删除后「数据库有、接口没有」不是 bug，是所有查询显式带 `deleted_at IS NULL` 的结果；不要用 `BaseMapper.selectById` 去查流水（它不会过滤软删行）——所以没有启用 `@TableLogic`。
- `ON DUPLICATE KEY UPDATE` 在「值没变」时返回 0，所以不能拿返回值的 0 当「没插入/失败」来判断；预算 upsert 不检查返回值。
- MySQL 的 `CHECK` 约束只从 8.0.16 起真正生效（5.7 会接受但忽略）；TiDB 上要实测。
- 月首日约定：`budget_month` 存 `DATE` 当月 1 号，加 `CHECK (DAY(budget_month)=1)` 兜底——文档里的约定管不住手，约束才管得住。

## 12. Spring Boot 与 Maven 的环境坑

- Spring Boot 不会自动读 `.env`。加 `spring.config.import: optional:file:.env[.properties]` 后才读（`.env` 已被 gitignore）。
- 用 JDK 25 编译/运行会报 `class file has wrong version 69` 之类；项目统一用 JDK 21（`JAVA_HOME=D:\cx332\jdk21`）。
- Maven 打包时如果旧的 jar 正被 `java -jar` 进程占用（Windows 文件锁），`spring-boot:repackage` 会报 `Unable to rename ... jar` —— 先停掉旧进程，或换端口。
- `mvn verify` 的 `maven-resources-plugin` 会把 `frontend/dist` 复制进 `target/classes/static`；如果只跑了 `mvn verify` 没先 `npm run build`，页面不在 jar 里（CI 里已经按顺序加了 `npm ci && npm run build`）。

## 13. TiDB 的 ALTER 不支持在同一句里用 AFTER 引用刚新增的列

- **现象**：本地 MySQL 的 91 个测试全过，部署到 ECS 连 TiDB 后 Flyway 报 `Migration V4__admin_role_and_audit.sql failed`。查 `flyway_schema_history`：V4 success=0；查 `users`：没有 role/enabled，也没有 admin_audit_log。
- **根因**：V4 写了 `ALTER TABLE users ADD COLUMN role ... AFTER display_name, ADD COLUMN enabled ... AFTER role;`。MySQL 8 允许同一句 ALTER 的 AFTER 引用刚加的新列，但 TiDB 报 `Unknown column 'role' in 'users'`。修复前用临时表在 TiDB 上复现了这条错误。
- **修复**：把 V4 拆成两条 ALTER（先加 role，再加 enabled AFTER role），再执行；TiDB 上没有留下部分 DDL，所以删除 success=0 的 history 行后重跑即可。
- **副作用**：V4 文件内容改了 → Flyway checksum 从 -1146332896 变成 1984851916。本地 MySQL 已应用旧版本，直接跑会 `Migration checksum mismatch`，要把本地 history 的 checksum 改成新值（或 fresh DB 重建）；生产只在 TiDB 失败状态，没有旧成功记录。
- **教训**：**MySQL 8 通过 ≠ TiDB 通过**。上线前要用生产同款数据库跑迁移；一个迁移里别让 AFTER 依赖同一句里新增的列。

## 面试时最值得讲的三个

1. **BUG-03**：「session 已写入却 500」——描述了副作用已发生、异常在成功路径最后才抛；能延伸到接口副作用 / 幂等 / 测试成功路径。
2. **BUG-02**：兜底 catch 把 405 变 500——讲异常处理设计中的「广度与语义」。
3. **BUG-04**：`<script>` 让 SQL 变 XML——讲 MyBatis 动态 SQL 与 XML 转义。
