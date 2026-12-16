package com.zeewoncode.pinmall.dto;


import lombok.Data;

import java.io.Serializable;

/**
 * 修改商品分类请求参数
 */
@Data
public class CategoryUpdateDTO implements Serializable {

    /** 分类名称 */
    private String name;
    /** 排序值，越小越靠前 */
    private Integer sort;
}
