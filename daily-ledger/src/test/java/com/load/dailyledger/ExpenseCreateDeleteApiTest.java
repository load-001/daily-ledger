package com.load.dailyledger;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.load.dailyledger.auth.LoginUser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// ExpenseController 的成功路径：POST 201 创建 + DELETE 204 删除
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ExpenseCreateDeleteApiTest {

    private static final LoginUser ME = new LoginUser(980001L, "ec@test.com", "ec", "x");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void createThenDeleteOwnExpense() throws Exception {
        String today = LocalDate.now(ZoneId.of("Asia/Shanghai")).toString();
        String body = objectMapper.writeValueAsString(Map.of(
            "amount", "12.34", "categoryId", 1, "expenseDate", today, "note", "api-created"));

        MvcResult created = mvc.perform(post("/api/expenses").with(user(ME)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.note").value("api-created"))
            .andReturn();

        JsonNode node = objectMapper.readTree(created.getResponse().getContentAsString());
        long id = node.get("id").asLong();

        mvc.perform(delete("/api/expenses/" + id).with(user(ME)).with(csrf()))
            .andExpect(status().isNoContent());

        mvc.perform(delete("/api/expenses/" + id).with(user(ME)).with(csrf()))
            .andExpect(status().isNotFound());
    }
}
