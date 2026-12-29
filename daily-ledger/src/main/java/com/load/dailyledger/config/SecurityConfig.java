package com.load.dailyledger.config;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

import java.io.IOException;

// 安全配置：Session 承载登录态，CSRF token 放 cookie，未登录统一返回 401 JSON
@Configuration
public class SecurityConfig {

    // 密码用 BCrypt 存哈希，登录时由 DaoAuthenticationProvider 自动比对
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, SecurityContextRepository repo) throws Exception {
        http
            // 登录态写进 Session会落到 Redis
            .securityContext(sc->sc.securityContextRepository(repo))

            // token 放 XSRF-TOKEN cookie，前端要读它塞请求头
            .csrf(csrf -> csrf
                .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse()))

            // 白名单只有取 token、注册、登录和健康检查，其余一律要登录
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/csrf", "/api/auth/register", "/api/auth/login",
                    "/actuator/health", "/error").permitAll()
                .requestMatchers("/swagger-ui/**", "/swagger-ui.html",
                    "/v3/api-docs", "/v3/api-docs/**").permitAll()
                // 前端 SPA 页面与静态资源匿名可拿（页面自己用 /api/auth/me 判断登录）
                .requestMatchers("/", "/login", "/expenses", "/reports", "/feedback", "/admin",
                    "/index.html", "/assets/**", "/favicon.ico", "/favicon.svg", "/icons.svg").permitAll()
                // 管理员接口必须先在这里拦住；不能只靠前端隐藏入口
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .anyRequest().authenticated())

            // 纯 JSON 接口：关掉 formLogin 的跳转和 httpBasic 的浏览器弹窗
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)

            //退出登录
            .logout(logout -> logout
                .logoutUrl("/api/auth/logout")
                .logoutSuccessHandler((req, res, auth)
                    -> res.setStatus(HttpServletResponse.SC_NO_CONTENT))
                .deleteCookies("SESSION")
                .invalidateHttpSession(true))

            // 未登录 401 JSON；已登录但权限不够 403 JSON（不要落成 Spring 默认 Forbidden 文本）
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req, res, ex)
                    -> writeJson(res, 401, "未登录"))
                .accessDeniedHandler((req, res, ex)
                    -> writeJson(res, 403, "无权限访问")));
        return http.build();
    }

    private static void writeJson(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":" + status + ",\"message\":\"" + message + "\"}");
    }

    // 暴露给 controller，登录时手动走一次用户名密码认证
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    // 显式声明用 HttpSession 存安全上下文，配合spring-session落到Redis
    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }
}
