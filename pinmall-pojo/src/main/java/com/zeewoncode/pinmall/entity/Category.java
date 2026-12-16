package com.zeewoncode.pinmall.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 商品分类实体，对应 category 表
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class Category {
    /** 主键 ID */
    private Long id;
    /** 父分类 ID */
    private Long parentId;
    /** 分类名称 */
    private String name;
    /** 分类层级 */
    private Integer level;
    /** 排序值 */
    private Integer sort;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
