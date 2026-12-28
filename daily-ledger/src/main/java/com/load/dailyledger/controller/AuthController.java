package com.load.dailyledger.controller;


import com.load.dailyledger.auth.CurrentUser;
import com.load.dailyledger.auth.LoginUser;
import com.load.dailyledger.dto.LoginForm;
import com.load.dailyledger.dto.RegisterForm;
import com.load.dailyledger.dto.UserView;
import com.load.dailyledger.service.AuthService;
import com.load.dailyledger.service.LoginAttemptGuard;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.authentication.DisabledException;

import java.util.Map;

// 认证接口：取 CSRF token、注册、登录、查当前用户
@Tag(name = "认证")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final LoginAttemptGuard loginAttemptGuard;

    public AuthController(AuthService authService, AuthenticationManager authenticationManager,
                          SecurityContextRepository securityContextRepository,
                          LoginAttemptGuard loginAttemptGuard) {
        this.authService = authService;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.loginAttemptGuard = loginAttemptGuard;
    }

    // 下发 CSRF token：返回 headerName 和 token，前端发 POST 时原样塞进请求头
    @Operation(summary = "获取 CSRF token")
    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("token", token.getToken(), "headerName", token.getHeaderName());
    }

    // 注册：邮箱归一化、查重、密码加密后入库，返回不含密码的用户信息
    @Operation(summary = "注册")
    @PostMapping("/register")
    public UserView register(@Valid @RequestBody RegisterForm form) {
        return authService.register(form);
    }

    // 登录：认证成功后手动把 SecurityContext 存进 Session，否则下一个请求不认
    @Operation(summary = "登录", description = "连续失败 5 次会锁定 5 分钟")
    @PostMapping("/login")
    public ResponseEntity<UserView> login(@Valid @RequestBody LoginForm form,
                                          HttpServletRequest request,
                                          HttpServletResponse response) {
        String email = form.getEmail().trim().toLowerCase();
        String ip = request.getRemoteAddr();

        if (loginAttemptGuard.isBlocked(email, ip)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, "300")
                .build();
        }

        try {
            Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, form.getPassword()));
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(auth);
            SecurityContextHolder.setContext(context);
            securityContextRepository.saveContext(context, request, response);

            loginAttemptGuard.onSuccess(email, ip);
            LoginUser user = (LoginUser) auth.getPrincipal();
            return ResponseEntity.ok(new UserView(user.id(), user.email(), user.displayName(), user.role()));
        } catch (DisabledException e) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "账号已被禁用");
        } catch (BadCredentialsException e) {
            loginAttemptGuard.onFailure(email, ip);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "邮箱或密码错误");
        }
    }

    // 当前用户：从会话里的 principal 取，不回查数据库
    @Operation(summary = "当前登录用户")
    @GetMapping("/me")
    public UserView me(Authentication authentication) {
        LoginUser user = CurrentUser.require(authentication);
        return new UserView(user.id(), user.email(), user.displayName(), user.role());
    }
}
