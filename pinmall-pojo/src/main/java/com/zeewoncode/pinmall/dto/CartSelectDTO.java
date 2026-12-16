package com.zeewoncode.pinmall.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 购物车商品选中状态修改请求参数
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CartSelectDTO implements Serializable {

    /** 购物车项 ID 列表 */
    private List<Long> ids;
    /** 是否选中 */
    private Boolean selected;
}
