package com.load.dailyledger.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.load.dailyledger.domain.Categories;
import com.load.dailyledger.mapper.CategoriesMapper;
import com.load.dailyledger.vo.CategoryView;
import org.springframework.stereotype.Service;

import java.util.List;

// 分类查询：系统公共分类 + 当前用户自己的分类
@Service
public class CategoryService {

    private final CategoriesMapper categoriesMapper;

    public CategoryService(CategoriesMapper categoriesMapper) {
        this.categoriesMapper = categoriesMapper;
    }

    // 按 sort_order 升序，相同的按 id 兜底，保证顺序稳定
    public List<CategoryView> listForUser(Long userId) {
        List<Categories> rows = categoriesMapper.selectList(
            new LambdaQueryWrapper<Categories>()
                .and(w -> w.eq(Categories::getUserId, 0L).or().eq(Categories::getUserId, userId))
                .orderByAsc(Categories::getSortOrder)
                .orderByAsc(Categories::getId));

        return rows.stream()
            .map(c -> new CategoryView(c.getId(), c.getName(), c.getIcon(), c.getSortOrder()))
            .toList();
    }
}
