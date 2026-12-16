package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.io.Serializable;
import java.util.List;

/**
 * 前端商品分类树节点展示对象
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Slf4j
public class CategoryNodeVO implements Serializable {

    /** 分类 ID */
    private Long id;
    /** 分类名称 */
    private String name;
    /** 分类层级 */
    private Integer level;
    /** 子分类列表 */
    private List<CategoryNodeVO> children;
}
