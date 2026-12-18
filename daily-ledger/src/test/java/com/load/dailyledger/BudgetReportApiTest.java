package com.load.dailyledger;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.load.dailyledger.auth.LoginUser;
import com.load.dailyledger.service.SummaryCache;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 预算 / 月报 Controller 的最基本路径，保证 Controller 的转发代码进覆盖率
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BudgetReportApiTest {

    private static final LoginUser ME = new LoginUser(960001L, "br@test.com", "br", "x");
    private static final YearMonth MONTH = YearMonth.of(2025, 10);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SummaryCache summaryCache;

    // 月报会写 Redis 缓存，事务回滚不了
    @AfterEach
    void clearCache() {
        summaryCache.evictMonthly(960001L, MONTH);
    }

    @Test
    void putThenGetBudget() throws Exception {
        mvc.perform(put("/api/budgets/2025-10").with(user(ME)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":3000}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.month").value("2025-10"));

        MvcResult result = mvc.perform(get("/api/budgets/2025-10").with(user(ME)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.month").value("2025-10"))
            .andReturn();

        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        assertEquals(0, new BigDecimal("3000").compareTo(node.get("amount").decimalValue()));
    }

    @Test
    void monthlyReportEndpointWorks() throws Exception {
        mvc.perform(get("/api/reports/monthly?month=2025-10").with(user(ME)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.month").value("2025-10"))
            .andExpect(jsonPath("$.dailyTrend.length()").value(31))
            .andExpect(jsonPath("$.maxDay").isEmpty());
    }
}
