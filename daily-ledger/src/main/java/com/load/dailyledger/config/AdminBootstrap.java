package com.load.dailyledger.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.load.dailyledger.domain.Users;
import com.load.dailyledger.mapper.UserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;

// 部署时提供 ADMIN_EMAIL + ADMIN_PASSWORD：只在管理员不存在时创建，不硬编码、不覆盖已有密码
@Slf4j
@Component
public class AdminBootstrap implements ApplicationRunner {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;

    public AdminBootstrap(UserMapper userMapper, PasswordEncoder passwordEncoder, Environment environment) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.environment = environment;
    }

    @Override
    public void run(ApplicationArguments args) {
        String rawEmail = environment.getProperty("ADMIN_EMAIL");
        String password = environment.getProperty("ADMIN_PASSWORD");
        if (rawEmail == null || rawEmail.isBlank() || password == null || password.isBlank()) {
            return;
        }

        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        Users existing = userMapper.selectOne(
            new LambdaQueryWrapper<Users>().eq(Users::getEmail, email));
        if (existing != null) {
            if (!"ADMIN".equals(existing.getRole())) {
                log.warn("ADMIN_EMAIL 对应的账号已存在但不是 ADMIN，未自动提升: {}", email);
            }
            return;
        }

        Users admin = new Users();
        admin.setEmail(email);
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setDisplayName("管理员");
        admin.setRole("ADMIN");
        admin.setEnabled(true);
        try {
            userMapper.insert(admin);
            log.info("已按 ADMIN_EMAIL 创建管理员: {}", email);
        } catch (DuplicateKeyException e) {
            log.warn("管理员创建跳过：邮箱已存在 {}", email);
        }
    }
}
