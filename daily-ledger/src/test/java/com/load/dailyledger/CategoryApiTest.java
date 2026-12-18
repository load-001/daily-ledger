package com.load.dailyledger;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.load.dailyledger.auth.LoginUser;
import com.load.dailyledger.domain.Categories;
import com.load.dailyledger.mapper.CategoriesMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 分类接口测试：系统分类 + 自己的私有分类，排除别人的
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CategoryApiTest {

    private static final LoginUser ME = new LoginUser(950001L, "cat@test.com", "cat", "x");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CategoriesMapper categoriesMapper;

    @Test
    void listReturnsSystemAndOwnCategoriesSorted() throws Exception {
        Categories own = new Categories();
        own.setUserId(950001L);
        own.setName("咖啡");
        own.setIcon("cup");
        own.setSortOrder(15);
        categoriesMapper.insert(own);

        Categories other = new Categories();
        other.setUserId(950002L);
        other.setName("别人的分类");
        other.setIcon("x");
        other.setSortOrder(5);
        categoriesMapper.insert(other);

        MvcResult result = mvc.perform(get("/api/categories").with(user(ME)))
            .andExpect(status().isOk())
            .andReturn();

        JsonNode arr = objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEquals(9, arr.size());
        assertEquals("餐饮", arr.get(0).get("name").asText());
        assertEquals("咖啡", arr.get(1).get("name").asText());
        assertEquals(15, arr.get(1).get("sortOrder").asInt());
        assertEquals("其他", arr.get(8).get("name").asText());

        for (JsonNode n : arr) {
            assertNotEquals("别人的分类", n.get("name").asText());
        }
    }
}
