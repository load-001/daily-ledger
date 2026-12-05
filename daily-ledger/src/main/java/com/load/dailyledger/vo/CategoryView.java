package com.load.dailyledger.vo;

// 分类下拉用的视图：只给前端要的字段，不带 userId、createdAt
public record CategoryView(Long id, String name, String icon, Integer sortOrder) {
}
