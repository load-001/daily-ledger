# Daily Ledger 前端

Vue 3 + Vite + Vue Router + Bootstrap 5 + Chart.js。

## 本地开发

先让后端（Spring Boot）跑在 8080，然后：

```powershell
npm install
npm run dev
```

打开 http://localhost:5173 。Vite 会把 `/api`、`/actuator` 代理到 8080，所以浏览器同源、Cookie 正常。

## 构建

```powershell
npm run build
```

产物在 `dist/`。在仓库根执行 `mvn -B verify` 时，`maven-resources-plugin` 会把 `frontend/dist` 复制到 Spring Boot 的 `target/classes/static`，打进 jar；之后 `java -jar` 直接 8080 就能同时访问接口和页面。
