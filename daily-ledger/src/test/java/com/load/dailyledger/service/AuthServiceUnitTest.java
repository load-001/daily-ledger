package com.load.dailyledger.service;

import com.load.dailyledger.domain.Users;
import com.load.dailyledger.dto.RegisterForm;
import com.load.dailyledger.mapper.UserMapper;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// 注册的并发兜底：查重通过后 INSERT 撞唯一键，要转成 409 而不是 500
class AuthServiceUnitTest {

    @Test
    void duplicateKeyOnInsertIsConvertedTo409() {
        UserMapper userMapper = mock(UserMapper.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(passwordEncoder.encode(any())).thenReturn("hash");
        when(userMapper.insert(any(Users.class))).thenThrow(new DuplicateKeyException("dup"));

        RegisterForm form = new RegisterForm();
        form.setEmail("dup@test.com");
        form.setPassword("pass1234");

        AuthService authService = new AuthService(userMapper, passwordEncoder);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> authService.register(form));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("邮箱已注册", ex.getReason());
    }
}
