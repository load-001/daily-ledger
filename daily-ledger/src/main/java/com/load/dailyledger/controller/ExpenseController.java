package com.load.dailyledger.controller;

import com.load.dailyledger.auth.CurrentUser;
import com.load.dailyledger.auth.LoginUser;
import com.load.dailyledger.dto.ExpenseCreateRequest;
import com.load.dailyledger.service.ExpenseService;
import com.load.dailyledger.vo.ExpenseView;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/expenses")
public class ExpenseController {

    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @PostMapping
    public ResponseEntity<ExpenseView> create(@Valid @RequestBody ExpenseCreateRequest req,
                                             Authentication authentication) {
        LoginUser me = CurrentUser.require(authentication);
        ExpenseView view = expenseService.create(me.id(), req);
        return ResponseEntity.status(HttpStatus.CREATED).body(view);
    }
}
