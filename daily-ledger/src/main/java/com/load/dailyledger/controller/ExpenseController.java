package com.load.dailyledger.controller;

import com.load.dailyledger.auth.CurrentUser;
import com.load.dailyledger.auth.LoginUser;
import com.load.dailyledger.dto.ExpenseCreateRequest;
import com.load.dailyledger.service.ExpenseService;
import com.load.dailyledger.vo.ExpenseView;
import com.load.dailyledger.vo.PageResult;
import com.load.dailyledger.vo.TodaySummary;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

// 支出接口：记一笔、今日汇总
@RestController
@RequestMapping("/api/expenses")
public class ExpenseController {

    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    // 记一笔支出：参数校验通过、分类归属校验通过后落库，返回 201 和新记录
    @PostMapping
    public ResponseEntity<ExpenseView> create(@Valid @RequestBody ExpenseCreateRequest req,
                                             Authentication authentication) {
        LoginUser me = CurrentUser.require(authentication);
        ExpenseView view = expenseService.create(me.id(), req);
        return ResponseEntity.status(HttpStatus.CREATED).body(view);
    }

    // 今日汇总：今天的总额、总笔数、各分类小计
    @GetMapping("/today")
    public TodaySummary today(Authentication authentication) {
        LoginUser me = CurrentUser.require(authentication);
        return expenseService.today(me.id());
    }

    // 按月分页查流水：不传 month 就是当前月
    @GetMapping
    public PageResult<ExpenseView> list(@RequestParam(required = false) String month,
                                        @RequestParam(defaultValue = "1") int page,
                                        @RequestParam(defaultValue = "20") int size,
                                        Authentication authentication) {
        LoginUser me = CurrentUser.require(authentication);
        return expenseService.listOfMonth(me.id(), month, page, size);
    }

    // 改一笔
    @PutMapping("/{id}")
    public ExpenseView update(@PathVariable Long id,
                              @Valid @RequestBody ExpenseCreateRequest req,
                              Authentication authentication) {
        LoginUser me = CurrentUser.require(authentication);
        return expenseService.update(me.id(), id, req);
    }

    // 删一笔（软删除），成功返回 204
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable Long id, Authentication authentication) {
        LoginUser me = CurrentUser.require(authentication);
        expenseService.remove(me.id(), id);
    }
}
