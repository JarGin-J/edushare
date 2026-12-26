package com.edushare.common.page;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 统一分页结构，对应设计文档 2.4 节：
 * {"records":[],"total":100,"page":1,"size":20,"pages":5}
 */
@Data
public class PageResult<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<T> records;
    private long total;
    private long page;
    private long size;
    private long pages;

    public static <T> PageResult<T> of(List<T> records, long total, long page, long size) {
        PageResult<T> p = new PageResult<>();
        p.setRecords(records);
        p.setTotal(total);
        p.setPage(page);
        p.setSize(size);
        p.setPages(size <= 0 ? 0 : (total + size - 1) / size);
        return p;
    }
}
