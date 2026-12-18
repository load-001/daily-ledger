package com.load.dailyledger;

import com.load.dailyledger.auth.LoginUser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 参数绑定失败要回 400，而不是被 Exception 兜底成 500
@SpringBootTest
@AutoConfigureMockMvc
class ExpenseParamBindingTest {

    private static final LoginUser TEST_USER =
        new LoginUser(900001L, "param_test@test.com", "tester", "x");

    @Autowired
    private MockMvc mvc;

    @Test
    void nonNumericCategoryIdReturns400() throws Exception {
        mvc.perform(get("/api/expenses").param("categoryId", "abc").with(user(TEST_USER)))
           .andExpect(status().isBadRequest())
           .andExpect(jsonPath("$.code").value(400))
           .andExpect(jsonPath("$.message").value(containsString("categoryId")));
    }

    @Test
    void nonNumericPageReturns400() throws Exception {
        mvc.perform(get("/api/expenses").param("page", "abc").with(user(TEST_USER)))
           .andExpect(status().isBadRequest())
           .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void numericCategoryIdStillReturns200() throws Exception {
        mvc.perform(get("/api/expenses").param("categoryId", "1").with(user(TEST_USER)))
           .andExpect(status().isOk());
    }
}
