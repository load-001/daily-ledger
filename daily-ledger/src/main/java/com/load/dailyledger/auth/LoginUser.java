package com.load.dailyledger.auth;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;

// 登录态里存的对象：实现 UserDetails 让 Spring Security 认，顺带带上 id 和昵称，省掉每次请求查库
// 登录态存 Redis 走 JDK 序列化，所以必须 Serializable
public record LoginUser(Long id, String email, String displayName, String passwordHash,
                        String role, boolean enabled)
    implements UserDetails, Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // 兼容现有测试/旧代码的四参构造：默认普通用户且启用
    public LoginUser(Long id, String email, String displayName, String passwordHash) {
        this(id, email, displayName, passwordHash, "USER", true);
    }

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority(isAdmin() ? "ROLE_ADMIN" : "ROLE_USER"));
    }

    @Override public String getPassword() { return passwordHash; }
    @Override public String getUsername() { return email; }
    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled() { return enabled; }
}
