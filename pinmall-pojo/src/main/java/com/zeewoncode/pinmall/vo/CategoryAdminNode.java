package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 后台商品分类树节点展示对象（含排序与商品数量）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CategoryAdminNode implements Serializable {

    /** 分类 ID */
    private Long id;
    /** 分类名称 */
    private String name;
    /** 分类层级 */
    private Integer level;
    /** 排序值 */
    private Integer sort;
    /** 该分类下的商品数量 */
    private Integer spuCount;
    /** 子分类列表 */
    private List<CategoryAdminNode> children;
}
