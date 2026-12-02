package com.load.dailyledger.controller;


import com.load.dailyledger.auth.CurrentUser;
import com.load.dailyledger.auth.LoginUser;
import com.load.dailyledger.dto.LoginForm;
import com.load.dailyledger.dto.RegisterForm;
import com.load.dailyledger.dto.UserView;
import com.load.dailyledger.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

// 认证接口：取 CSRF token、注册、登录、查当前用户
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;

    public AuthController(AuthService authService, AuthenticationManager authenticationManager, SecurityContextRepository securityContextRepository) {
        this.authService = authService;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
    }

    // 下发 CSRF token：返回 headerName 和 token，前端发 POST 时原样塞进请求头
    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("token", token.getToken(), "headerName", token.getHeaderName());
    }

    // 注册：邮箱归一化、查重、密码加密后入库，返回不含密码的用户信息
    @PostMapping("/register")
    public UserView register(@Valid @RequestBody RegisterForm form) {
        return authService.register(form);
    }

    // 登录：认证成功后手动把 SecurityContext 存进 Session，否则下一个请求不认
    @PostMapping("/login")
    public UserView login(@Valid @RequestBody LoginForm form , HttpServletRequest request,
                      HttpServletResponse response) {
        String email = AuthService.normalize(form.getEmail());
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, form.getPassword()));
        } catch (AuthenticationException e) {
            // 邮箱不存在和密码错都回同一句，不泄露哪个邮箱注册过
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "邮箱或密码错误！");
        }

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);

        return authService.findByEmail(email);

    }

    // 当前用户：从会话里的 principal 取，不回查数据库
    @GetMapping("/me")
    public UserView me(Authentication authentication) {
        LoginUser user = CurrentUser.require(authentication);
        return new UserView(user.id(), user.email(), user.displayName());
    }


}
