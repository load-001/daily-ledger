package com.load.dailyledger.auth;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

// 从 Authentication 里取当前登录用户，取不到就抛 401
public final class CurrentUser {

    private CurrentUser() {}

    // 只认 LoginUser 类型的 principal，匿名请求的 principal 是字符串 anonymousUser
    public static LoginUser require(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof LoginUser user) {
            return user;
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "未登录");
    }
}
