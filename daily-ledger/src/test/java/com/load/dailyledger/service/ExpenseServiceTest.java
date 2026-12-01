package com.load.dailyledger.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.load.dailyledger.domain.Categories;
import com.load.dailyledger.dto.ExpenseCreateRequest;
import com.load.dailyledger.mapper.CategoriesMapper;
import com.load.dailyledger.vo.ExpenseView;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class ExpenseServiceTest {

    @Autowired
    private ExpenseService expenseService;

    @Autowired
    private CategoriesMapper categoriesMapper;

    private Categories systemCategory() {
        return categoriesMapper.selectOne(new LambdaQueryWrapper<Categories>()
                .eq(Categories::getUserId, 0L)
                .last("limit 1"));
    }

    @Test
    void createWithSystemCategory() {
        Categories system = systemCategory();
        assertNotNull(system, "seed 数据里应该有 user_id = 0 的系统分类");

        ExpenseView view = expenseService.create(1L,
                new ExpenseCreateRequest(new BigDecimal("35.50"), system.getId(),
                        LocalDate.of(2026, 11, 30), "午饭"));

        assertNotNull(view.id());
        assertEquals(0, new BigDecimal("35.50").compareTo(view.amount()));
        assertEquals(system.getName(), view.categoryName());
    }

    @Test
    void createWithOwnPrivateCategory() {
        Categories mine = new Categories();
        mine.setUserId(1L);
        mine.setName("宠物" + System.nanoTime());
        mine.setIcon("paw");
        mine.setSortOrder(1);
        categoriesMapper.insert(mine);

        ExpenseView view = expenseService.create(1L,
                new ExpenseCreateRequest(new BigDecimal("88.00"), mine.getId(),
                        LocalDate.of(2026, 11, 30), "猫粮"));

        assertNotNull(view.id());
    }

    @Test
    void createWithOthersPrivateCategoryIsRejected() {
        Categories others = new Categories();
        others.setUserId(2L);
        others.setName("私房钱" + System.nanoTime());
        others.setIcon("lock");
        others.setSortOrder(1);
        categoriesMapper.insert(others);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> expenseService.create(1L,
                        new ExpenseCreateRequest(new BigDecimal("10.00"), others.getId(),
                                LocalDate.of(2026, 11, 30), null)));

        assertEquals(400, ex.getStatusCode().value());
    }

    @Test
    void createWithUnknownCategoryIsRejected() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> expenseService.create(1L,
                        new ExpenseCreateRequest(new BigDecimal("10.00"), 999999L,
                                LocalDate.of(2026, 11, 30), null)));

        assertEquals(400, ex.getStatusCode().value());
    }
}
