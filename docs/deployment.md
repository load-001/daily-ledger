# 部署手册：Render Free + TiDB Cloud Serverless + Redis Cloud

> 方案一（零成本）。**状态：配置文件已准备好，账号注册与点击部署需要你本人操作。**
> 免费额度和控制台名称可能调整，以各官网当天页面为准。

## 0. 部署后的结构

```
浏览器
  └─ https://<你的服务>.onrender.com   （Render Free，Docker）
        ├─ Spring Boot 3.2.5 / Java 21（同一个 jar 里带 Vue 前端）
        ├─ TiDB Cloud Serverless（MySQL 协议，TLS）
        └─ Redis Cloud Free（Session + 缓存 + 登录限流）
```

前端的 `dist` 已打进 jar，**不需要单独部署前端，也没有 CORS**。

本次新增的文件：

| 文件 | 作用 |
|---|---|
| `Dockerfile`（仓库根） | 多阶段构建：node:22 构建前端 → maven+eclipse-temurin-21 打 jar → eclipse-temurin:21-jre 运行 |
| `.dockerignore` | 排除 .git / node_modules / target / .env / docs 等 |
| `daily-ledger/src/main/resources/application-prod.yml` | 生产 profile：PORT、TiDB TLS URL、Redis 用户名密码 SSL、Secure Cookie、forward headers；关闭 SQL 日志 / Swagger 详情 |
| `render.yaml`（仓库根） | Render Blueprint：free、singapore、docker、healthCheckPath、环境变量（Secret 标 `sync:false` 等你填） |

## 1. 先注册三个免费账号

| 服务 | 用途 | 免费档（写稿时） | 备注 |
|---|---|---|---|
| Render | 跑 Docker 服务 | Free Web Service，512 MB 内存；15 分钟无流量休眠 | 通常 GitHub 登录即可 |
| TiDB Cloud | MySQL | Serverless 免费额度（5 GiB） | 选 Serverless，不是 Dedicated |
| Redis Cloud | Redis | Free 30 MB | 也可以用 Upstash Redis 免费档替代 |

> 三家的免费政策会变；如果注册页要求绑卡，先看清楚是“验证”还是“扣费”。不要为了它换数据库（比如换 PostgreSQL）。

## 2. TiDB Cloud Serverless

1. 登录 [tidbcloud.com](https://tidbcloud.com) → **Create Cluster** → 选 **Serverless** → 区域选 **Singapore**（离你近）。
2. 等待集群 Ready → 打开 **SQL Editor**，执行：

   ```sql
   CREATE DATABASE IF NOT EXISTS daily_ledger;
   ```

3. 点 **Connect** → 记下：
   - Host（形如 `gateway01.ap-southeast-1.prod.aws.tidbcloud.com`）
   - Port：`4000`
   - User（形如 `xxxxx.root` —— 注意不是字面 `root`）
   - Password
4. 网络访问：如果控制台有 IP Access List，把 Render 的出口 IP 加进去，或允许公共访问（`0.0.0.0/0`）。
5. TLS：TiDB Serverless 要求 TLS。`application-prod.yml` 的 URL 已经带；
   - 使用 `sslMode=REQUIRED` 加密连接（不校验证书身份）；
   - 如需更严格可换 `sslMode=VERIFY_IDENTITY`（要配 TiDB 的 CA 证书 / trust store）。

**上线前的兼容性验证**：TiDB 兼容 MySQL 协议但不是 Oracle MySQL。第一次启动时 Flyway 会跑 V1~V3：
- V1 的 `utf8mb4_0900_ai_ci`、V2 的 `CHECK (DAY(budget_month)=1)` 如果 TiDB 不支持，会在启动日志里看到 DDL 报错；
- 这时先看 Flyway/Console 的第一条错误，不要瞎改 V1（本地 Flyway 已有 checksum）。需要的话我们单独开新迁移适配 TiDB。
- 就算 TiDB 接受了 `CHECK` 语法，也可能不强制执行：上线后用 SQL Editor 插一条 `'2026-12-15'` 的预算验证它是否被拒绝。

## 3. Redis Cloud

1. 在 [redis.io/cloud](https://redis.io/cloud)（或 Redis Cloud 控制台）→ **New database**。
2. 选 **Free**（30 MB），区域尽量选 Singapore / 离 Render 近的；名字随意。
3. 创建后进入数据库的配置页，记下：
   - Host（Endpoint）
   - Port
   - Username：通常 `default`
   - Password
   - 是否有 TLS（`rediss://` / SSL）；有就设 `REDIS_SSL_ENABLED=true`，没有就设 `false`
4. 填到 Render 的环境变量（见下表）。
5. 备选 **Upstash Redis**（Free）：Host / Port 一般是 `6379`、用户名 `default`、密码、**TLS 必须开**（`REDIS_SSL_ENABLED=true`）。

## 4. 推代码 → Render 部署

先确认本地代码已提交并推送（这轮报纸主题的改动也一起）：

```powershell
cd D:\cx332\Projects\daily-ledger
git add -A
git commit -m "feat: newspaper theme and Render deployment config"
git push origin main
```

然后在 Render：

1. Dashboard → **Add new** → **Blueprint**（或 New → Web Service）。
2. 选择 `load-001/daily-ledger` 仓库 → Render 会读到 `render.yaml` → **Apply**。
3. 页面会让你填 `sync: false` 的秘密变量：
   - `DB_HOST`、`DB_USER`、`DB_PASSWORD`：TiDB 的 Host / User / Password
   - `REDIS_HOST`、`REDIS_PORT`、`REDIS_USERNAME`、`REDIS_PASSWORD`：Redis 的
   - `ADMIN_EMAIL`、`ADMIN_PASSWORD`：首次启动要创建的管理员邮箱和密码（**必须一起填**；密码不要写进 Git）
4. 其他已经在 `render.yaml` 里写好，**不要改**：

| 环境变量 | 值 | 为什么 |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` | 激活 `application-prod.yml`；不设会连 localhost:3307 |
| `DB_PORT` | `4000` | TiDB Serverless 端口 |
| `DB_NAME` | `daily_ledger` | 刚才建的库 |
| `REDIS_SSL_ENABLED` | `true` | Redis Cloud/Upstash 的 TLS；若明确是非 TLS 端，改 `false` |
| `SPRINGDOC_ENABLED` | `false` | 生产不暴露 Swagger |
| `JAVA_TOOL_OPTIONS` | `-Xmx300m` | 自由实例只有 512 MB 内存，限制堆大小 |
| `TZ` | `Asia/Shanghai` | 与业务时区一致 |
| `ADMIN_EMAIL`（sync:false） | 你的管理员邮箱 | 首次启动时创建 ADMIN |
| `ADMIN_PASSWORD`（sync:false） | 强密码 | 只用于首次创建，BCrypt 存库；不会覆盖已有账号 |

> `AdminBootstrap` 只在 `ADMIN_EMAIL` 的账号**不存在**时创建 ADMIN。如果邮箱已经是普通用户，不会自动提升；需要改数据库 `UPDATE users SET role='ADMIN' WHERE email='...';` 并重新登录。至少 8 位、建议 12 位以上。

5. **Create Web Service / Apply**，等构建（第一次拉 Docker 镜像 + Maven 依赖，约 5–10 分钟）。
6. 成功后复制页面上的 `https://xxx.onrender.com` 地址。

> 不用 Render Blueprint 的话：New → Web Service → Runtime 选 Docker，Dockerfile Path `./Dockerfile`，Region Singapore，Plan Free，Health Check Path `/actuator/health`，然后手动填同样的环境变量。

Build 步骤大致是：`node:22 npm ci && npm run build` → `maven package -DskipTests`（会把 dist 复制进 jar）→ 运行 `java -jar`。
**测试不在 Docker 构建里跑**（构建时没有 MySQL/Redis）；测试和覆盖率由 GitHub Actions 管。

## 5. 上线后验收

| # | 操作 | 期望 |
|---|---|---|
| 1 | `GET https://<域名>/actuator/health` | 200，`{"status":"UP"}`（生产不显示 db 细节） |
| 2 | 打开 `https://<域名>/` | 自动到 `/login`，显示**报纸风的登录页** |
| 3 | 注册新账号 → 登录 | 200，进入首页 |
| 4 | 记一笔 → 今日总额、流水、月报 | 数字一致 |
| 5 | 刷新 `/expenses`、`/reports` | 不 404（SPA 转发正常） |
| 6 | 退出 → 登录页；用未注册邮箱登录 | 提示「邮箱或密码错误」，不是 Forbidden |
| 7 | 访问 `/swagger-ui.html` | 404（生产关闭） |
| 8 | 浏览器 Cookie | `SESSION` / `XSRF-TOKEN` 带 `Secure`、`HttpOnly` |
| 9 | 等 15 分钟后访问 | 能唤醒；首页可能慢几十秒（Render Free 休眠，不是 bug） |
| 10 | 用 `ADMIN_EMAIL` 的管理员登录 | 顶部出现「管理」入口，`/admin` 可进，概览/用户列表有数据 |
| 11 | 普通账号访问 `/api/admin/overview` | 403 JSON `{"code":403,"message":"无权限访问"}` |
| 12 | 管理员禁用普通账号，再让该账号登录 | 403「账号已被禁用」；重新启用后可登录；`admin_audit_log` 多一行 |
| 13 | 管理员点自己禁用；或禁用最后一个启用的 ADMIN | 400，状态不变，不写审计 |

**测试限流用真实 IP**：`forward-headers-strategy=framework` 已经打开，Render 的 `X-Forwarded-For` 会被 Tomcat 解析。第一次请求后可用日志确认没有全站同一个 IP。

## 6. 常见失败与处理

| 症状 | 可能原因 | 处理 |
|---|---|---|
| 启动 `Connection refused` 到 localhost:3307 | `SPRING_PROFILES_ACTIVE` 没设 / 不是 `prod` | 确认环境变量；看 startup log 里 active profile |
| `SSLHandshakeException` / `Communications link failure` | `DB_HOST` 写错、没加 `sslMode=REQUIRED`、IP access list 没放行 | 核对 TiDB Connect 页；检查 URL 里的 `sslMode=REQUIRED`；允许 Render 出口 IP |
| Flyway DDL 报 `Unknown collation` 或 `CHECK` 相关 | TiDB 对 V1 的 `utf8mb4_0900_ai_ci` / V2 的 CHECK 兼容性 | 保留日志错误原文，新开迁移适配，不改已执行的 V1 |
| `WRONGPASS` / `NOAUTH` | Redis 用户名密码不对，或把 TLS 端当非 TLS 用 | 核对 Redis 控制台；`REDIS_SSL_ENABLED` true/false 都试一次，并看启动日志 |
| `OutOfMemoryError` / 502 | 512MB 内存太小 | 确认 `JAVA_TOOL_OPTIONS=-Xmx300m`；调小 Hikari 最大连接数（prod 里已设 5） |
| Build 超时 | 免费构建资源少 / Maven 下载慢 | 重试；日志里看卡在哪一步 |
| 首屏慢 / 请求超时 | Render Free 15 分钟无流量会休眠 | 等 30–60 秒重试；演示前先访问一次热身 |

## 7. 上线成功后

1. 把线上地址写进 `README.md` 的「当前状态 / 截图」附近，并把「在线演示尚未部署」改掉。
2. 如果展示环境用测试账号：注册一个 `demo@...` 并录几条数据（或提前写好 seed SQL）。
3. 在 GitHub 的 Render 项目里把自动部署保持开启；之后每次 push 到 main 会自动重建。
4. 做一次「手机浏览器」冒烟：登录 → 记一笔 → 看月报。
5. 妥善保管 DB_PASSWORD / REDIS_PASSWORD，只放 Render 环境变量里，不要进 Git。

## 8. 费用 / 清理

- Render Free：每周 750 实例小时，15 分钟无流量休眠 → 足够演示；随时在控制台 suspend/delete。
- TiDB Serverless / Redis Cloud Free：用完免费额度前注意控制台告警；不要压测。
- 真的要去掉：Render 删 service → TiDB 删 cluster → Redis 删数据库即可。
