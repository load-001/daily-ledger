package com.load.dailyledger.vo;

import java.util.List;

// 通用分页结果：当前页数据、总条数、页码、每页条数、总页数
public record PageResult<T>(
    List<T> records,
    long total,
    int page,
    int size,
    int pages) {

    // 由数据、总数、页码、每页条数组装分页结果，总页数在这里算
    public static <T> PageResult<T> of(List<T> records, long total, int page, int size) {
        // 向上取整，3 条每页 2 条时是 2 页
        int pages = size <= 0 ? 0 : (int) ((total + size - 1) / size);
        return new PageResult<>(records, total, page, size, pages);
    }
}
