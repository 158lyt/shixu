package com.shixu.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 统一分页结构：content / totalElements / totalPages / number / size，number 从 0 开始 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PageResult<T> {
    private List<T> content;
    private long totalElements;
    private int totalPages;
    private int number;
    private int size;

    public static <T> PageResult<T> of(List<T> content, long totalElements, int number, int size) {
        int totalPages = size <= 0 ? 0 : (int) ((totalElements + size - 1) / size);
        return new PageResult<>(content, totalElements, totalPages, number, size);
    }

    /** 页码/页大小兜底：page 从 0 开始，size 默认 10、最大 100 */
    public static int page(Integer page) {
        return (page == null || page < 0) ? 0 : page;
    }

    public static int size(Integer size) {
        if (size == null || size <= 0) {
            return 10;
        }
        return Math.min(size, 100);
    }
}
