package com.load.dailyledger.config;

import com.load.dailyledger.domain.Users;
import com.load.dailyledger.mapper.UserMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// ADMIN_EMAIL / ADMIN_PASSWORD 初始化管理员：不存在才创建，不覆盖已有账号
class AdminBootstrapTest {

    @Test
    void createsAdminFromEnvOnlyWhenMissing() {
        UserMapper mapper = mock(UserMapper.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        MockEnvironment env = new MockEnvironment()
            .withProperty("ADMIN_EMAIL", " NewAdmin@Test.com ")
            .withProperty("ADMIN_PASSWORD", "adminpass");
        when(mapper.selectOne(any())).thenReturn(null);
        when(encoder.encode("adminpass")).thenReturn("bcrypt-hash");

        new AdminBootstrap(mapper, encoder, env).run(null);

        ArgumentCaptor<Users> captor = ArgumentCaptor.forClass(Users.class);
        verify(mapper).insert(captor.capture());
        Users admin = captor.getValue();
        assertEquals("newadmin@test.com", admin.getEmail());
        assertEquals("ADMIN", admin.getRole());
        assertTrue(admin.getEnabled());
        assertEquals("bcrypt-hash", admin.getPasswordHash());
        assertEquals("管理员", admin.getDisplayName());
    }

    @Test
    void noEnvDoesNothing() {
        UserMapper mapper = mock(UserMapper.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        new AdminBootstrap(mapper, encoder, new MockEnvironment()).run(null);
        verifyNoInteractions(mapper, encoder);
    }

    @Test
    void existingUserIsNotPromotedOrOverwritten() {
        UserMapper mapper = mock(UserMapper.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        MockEnvironment env = new MockEnvironment()
            .withProperty("ADMIN_EMAIL", "old@test.com")
            .withProperty("ADMIN_PASSWORD", "adminpass");
        Users existing = new Users();
        existing.setEmail("old@test.com");
        existing.setRole("USER");
        when(mapper.selectOne(any())).thenReturn(existing);

        new AdminBootstrap(mapper, encoder, env).run(null);

        verify(mapper, never()).insert(any());
        verifyNoInteractions(encoder);
        assertEquals("USER", existing.getRole());
    }
}
