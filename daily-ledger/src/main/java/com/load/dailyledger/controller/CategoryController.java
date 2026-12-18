package com.load.dailyledger.controller;

import com.load.dailyledger.auth.CurrentUser;
import com.load.dailyledger.auth.LoginUser;
import com.load.dailyledger.service.CategoryService;
import com.load.dailyledger.vo.CategoryView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 分类接口
@Tag(name = "分类")
@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    // 分类列表：系统公共分类 + 自己的自定义分类
    @Operation(summary = "分类列表")
    @GetMapping
    public List<CategoryView> list(Authentication authentication) {
        LoginUser me = CurrentUser.require(authentication);
        return categoryService.listForUser(me.id());
    }
}
