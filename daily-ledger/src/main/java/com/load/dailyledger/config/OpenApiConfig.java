package com.load.dailyledger.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// OpenAPI 文档的基本信息：打开 Swagger UI 时显示在页面顶部
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI dailyLedgerOpenAPI() {
        return new OpenAPI().info(new Info()
            .title("Daily Ledger API")
            .version("v0.5.0")
            .description("个人记账应用接口文档。除认证接口外都需要登录（Session Cookie + 写请求 CSRF token）。"));
    }
}
