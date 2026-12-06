package com.load.dailyledger;

import com.load.dailyledger.auth.LoginUser;
import com.load.dailyledger.domain.Expenses;
import com.load.dailyledger.mapper.ExpensesMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 越权集成测试：A 和 B 两个用户，验证彼此的数据完全隔离
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ExpenseIsolationTest {

    private static final Long USER_A = 900001L;
    private static final Long USER_B = 900002L;

    private static final LoginUser A = new LoginUser(USER_A, "iso_a@test.com", "A", "x");
    private static final LoginUser B = new LoginUser(USER_B, "iso_b@test.com", "B", "x");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ExpensesMapper expensesMapper;

    // 直接插库准备数据，不经过 service：避免用被测代码证明被测代码
    private long givenExpense(Long userId, String amount, String note) {
        Expenses e = new Expenses();
        e.setUserId(userId);
        e.setCategoryId(1L);
        e.setAmount(new BigDecimal(amount));
        e.setExpenseDate(LocalDate.now());
        e.setNote(note);
        expensesMapper.insert(e);
        return e.getId();
    }

    private String body(String note) {
        return """
                {"amount": 1.00, "categoryId": 1, "expenseDate": "%s", "note": "%s"}
                """.formatted(LocalDate.now(), note);
    }

    @Test
    void listShowsOnlyOwnExpenses() throws Exception {
        givenExpense(USER_A, "100.00", "A-own");
        givenExpense(USER_B, "50.00", "B-own");

        mvc.perform(get("/api/expenses").with(user(A)))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.total").value(1))
           .andExpect(jsonPath("$.records[0].note").value("A-own"));
    }

    @Test
    void todaySummaryExcludesOthersExpenses() throws Exception {
        givenExpense(USER_A, "100.00", "A-own");

        mvc.perform(get("/api/expenses/today").with(user(B)))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.total").value(0))
           .andExpect(jsonPath("$.count").value(0));
    }

    @Test
    void cannotUpdateOthersExpense() throws Exception {
        long idA = givenExpense(USER_A, "100.00", "A-own");

        mvc.perform(put("/api/expenses/" + idA)
                .with(user(B)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body("hacked")))
           .andExpect(status().isNotFound())
           .andExpect(jsonPath("$.message").value("流水不存在"));

        Expenses still = expensesMapper.selectById(idA);
        assertNotNull(still);
        assertNull(still.getDeletedAt());
        assertEquals(0, still.getAmount().compareTo(new BigDecimal("100.00")));
        assertEquals("A-own", still.getNote());
    }

    @Test
    void cannotDeleteOthersExpense() throws Exception {
        long idA = givenExpense(USER_A, "100.00", "A-own");

        mvc.perform(delete("/api/expenses/" + idA).with(user(B)).with(csrf()))
           .andExpect(status().isNotFound());

        // 关键：状态码对不代表数据没被动过，回查这一行
        Expenses still = expensesMapper.selectById(idA);
        assertNotNull(still);
        assertNull(still.getDeletedAt());
    }

    @Test
    void ownerCanStillUpdateOwnExpense() throws Exception {
        long idA = givenExpense(USER_A, "100.00", "A-own");

        mvc.perform(put("/api/expenses/" + idA)
                .with(user(A)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body("changed-by-owner")))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.note").value("changed-by-owner"));
    }
}
