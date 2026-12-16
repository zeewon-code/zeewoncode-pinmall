package com.zeewoncode.pinmall.result;

import com.github.pagehelper.PageInfo;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * 分页查询结果
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PageResult<T> implements Serializable {
    private Integer total; // 总记录数
    private Integer size; // 每页条数
    /** 当前页码 */
    private Integer page;
    /** 总页数 */
    private Integer pages;
    /** 当前页数据列表 */
    private List<T> records;

    /**
     * 构建空分页结果：保留分页元信息，数据列表固定为空集合
     *
     * @param pageInfo PageHelper 分页信息
     * @return 不含数据的分页结果
     */
    public static <T> PageResult<T> empty(PageInfo pageInfo) {
        PageResult<T> result = new PageResult<>();
        // 1. 复制分页元信息
        result.setPage(pageInfo.getPageNum());
        result.setSize(pageInfo.getPageSize());
        result.setPages(pageInfo.getPages());
        result.setTotal((int) pageInfo.getTotal());       // 注意：total 可能为 0 也可能不为 0
        // 2. 数据列表强制设为不可变空集合
        result.setRecords(Collections.emptyList());
        return result;
    }
    /**
     * 构建分页结果：复制分页元信息并填充当前页数据
     *
     * @param pageInfo PageHelper 分页信息
     * @param records  当前页数据列表
     * @return 分页结果
     */
    public static <T> PageResult<T> of(PageInfo pageInfo, List<T> records) {
        PageResult<T> result = new PageResult<>();
        // 1. 复制分页元信息
        result.setPage(pageInfo.getPageNum());
        result.setSize(pageInfo.getPageSize());
        result.setPages(pageInfo.getPages());
        result.setTotal((int) pageInfo.getTotal());       // 注意：total 可能为 0 也可能不为 0
        // 2. 复制数据列表
        result.setRecords(records);
        return result;
    }
}
