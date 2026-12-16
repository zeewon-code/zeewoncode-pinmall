package com.zeewoncode.pinmall.mapper.po;

import lombok.Data;

/**
 * 分类树查询结果行，承载节点基础信息与直接挂载的商品数
 */
@Data
public class CategoryTreeRows {
    /** 分类 ID */
    private Long id;
    /** 父分类 ID */
    private Long parentId;
    /** 分类名称 */
    private String name;
    /** 分类层级 */
    private Integer level;
    /** 排序值 */
    private Integer sort;
    private Integer spuCount;   // 直接挂载的商品数，后续一级节点再加总
}
