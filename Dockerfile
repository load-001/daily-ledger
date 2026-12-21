# syntax=docker/dockerfile:1

# 1) 前端：Node 22 + npm ci + Vite build -> dist
FROM node:22-alpine AS frontend-build
WORKDIR /build/frontend
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# 2) 后端：Maven + JDK 21；把 dist 放到 ../frontend/dist，交给 maven-resources-plugin 复制进 static
FROM maven:3.9-eclipse-temurin-21 AS backend-build
WORKDIR /build
COPY daily-ledger/pom.xml daily-ledger/pom.xml
COPY daily-ledger/src daily-ledger/src
COPY --from=frontend-build /build/frontend/dist frontend/dist
RUN mvn -B -q -f daily-ledger/pom.xml -DskipTests package

# 3) 运行时：只有 JRE 21 + 一个 jar
FROM eclipse-temurin:21-jre AS runtime
WORKDIR /app
COPY --from=backend-build /build/daily-ledger/target/daily-ledger-0.0.1-SNAPSHOT.jar app.jar
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70.0"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
