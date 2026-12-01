package com.load.dailyledger.service;

import com.load.dailyledger.domain.Categories;
import com.load.dailyledger.domain.Expenses;
import com.load.dailyledger.dto.ExpenseCreateRequest;
import com.load.dailyledger.mapper.CategoriesMapper;
import com.load.dailyledger.mapper.ExpensesMapper;
import com.load.dailyledger.vo.ExpenseView;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ExpenseService {

    private final ExpensesMapper expensesMapper;
    private final CategoriesMapper categoriesMapper;

    public ExpenseService(ExpensesMapper expensesMapper, CategoriesMapper categoriesMapper) {
        this.expensesMapper = expensesMapper;
        this.categoriesMapper = categoriesMapper;
    }

    public ExpenseView create(Long userId, ExpenseCreateRequest req) {
        Categories category = categoriesMapper.findOwned(req.categoryId(), userId);
        if (category == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "分类不存在");
        }

        Expenses expense = new Expenses();
        expense.setUserId(userId);
        expense.setCategoryId(category.getId());
        expense.setAmount(req.amount());
        expense.setExpenseDate(req.expenseDate());
        expense.setNote(req.note() == null ? "" : req.note());
        expensesMapper.insert(expense);

        return new ExpenseView(expense.getId(),
                expense.getAmount(),
                category.getId(),
                category.getName(),
                category.getIcon(),
                expense.getExpenseDate(),
                expense.getNote());
    }
}
