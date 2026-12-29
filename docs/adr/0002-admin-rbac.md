# ADR 0002 · v1.1 管理员角色与最小 RBAC

- 状态：已接受（v1.1 已实现）
- 日期：2026-12-28
- 相关：[PRD 第 11 节](../prd.md)、[架构第 8 节](../architecture.md)

## 背景

v1.0 是「个人每日记账」：所有用户权限相同，数据以 `user_id` 强隔离，MVP 明确不做后台管理。
但项目要用在简历 / 面试里，需要能展示**服务端权限控制**的企业级意识：角色、最小权限、审计与越权测试。
不能只在前端藏一个「管理」菜单或代码里 hard-code 一个 admin 账号——那样既不安全，也经不起追问。

## 决策

1. **轻量 RBAC**：只保留 `USER` / `ADMIN` 两个角色，放在 `users.role` 一列（默认 `USER`）。
   新注册用户永远是 `USER`，注册 DTO 不接受 `role`。
2. **服务端强制**：`SecurityConfig` 在 `anyRequest().authenticated()` 之前配
   `requestMatchers("/api/admin/**").hasRole("ADMIN")`。401 沿用已有 EntryPoint；
   另加 `accessDeniedHandler` 返回统一 JSON 403。
3. **最小管理面**：
   - `GET /api/admin/overview`：平台聚合统计（不返回任何人的流水明细）
   - `GET /api/admin/users`：用户列表 / 搜索，VO 里不出现 `passwordHash`
   - `PATCH /api/admin/users/{id}/status`：启用 / 禁用用户
   ADMIN 默认**不能**查看普通用户的流水明细——避免为了「看上去后台全」而无限扩大权益。
4. **安全边界**：不能禁用自己；不能禁用最后一个可用 ADMIN。
5. **审计**：管理员每次成功写操作记 `admin_audit_log`（管理员 id、动作、目标、时间、结果摘要）；
   不记密码、Session、完整 token。
6. **账号启用**：`users.enabled` 为 false 时不能再次登录；已有 Session 最长 30 分钟自然过期。
   「立即踢下线」需要 Spring Session principal index，列入后续增强。
7. **管理员初始化**：启动时读取环境变量（例如 `ADMIN_EMAIL` / `ADMIN_PASSWORD`），只在不存在时创建 ADMIN；
   密码 BCrypt，不入代码、不入迁移、不打印日志。

## 后果

- 已新增 Flyway `V4`：`users.role`、`users.enabled`、`admin_audit_log`；
  `LoginUser` / `UserView` 增加 `role`；前端 `/api/auth/me` 的返回里带上 role。
- `LoginUser.getAuthorities()` 已按角色返回 `ROLE_USER` / `ROLE_ADMIN`。
- 已新增 `AdminController` / `AdminService` / `AdminUserView` / `AdminAuditLogMapper` / `AdminBootstrap`、前端 `/admin` 页面与守卫。
- 已新增权限矩阵、边界、审计等测试：`AdminApiTest` 10 条 + `AdminBootstrapTest` 3 条，测试总数 91，行覆盖率 96.2%。
- 已新增管理员初始化环境变量（`ADMIN_EMAIL` / `ADMIN_PASSWORD`）；多一个需要运维管理的 secret。

## 被否决的方案

| 方案 | 不采用的原因 |
|---|---|
| 不做管理员 | 简历项目缺少「服务端鉴权 / RBAC」的可讲点（本次重新决策） |
| 只在前端隐藏入口 | 不能算权限控制：直接调 API 就绕过 |
| 另建 admin 表 / 另一套登录 | 两套凭据、两套 Session，复杂且不必要 |
| 多角色、菜单权限矩阵、完整 RBAC | 个人记账项目的规模撑不起来，过度设计 |
| 管理员可直接查看所有用户流水 | 隐私面太大、需要理由与更强审计；v1.1 只做聚合统计 |

## 验收

见 [PRD 11.6](../prd.md) 与 [测试报告第 7 节](../test-report.md)。
