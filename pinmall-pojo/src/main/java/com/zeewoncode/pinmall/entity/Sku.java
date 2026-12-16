package com.zeewoncode.pinmall.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 商品规格实体类
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Sku implements Serializable {
    private Long id; // 主键 ID
    private Long spuId; // 所属商品 ID
    private String specs; //规格描述
    private BigDecimal price; // 售价（元）
    private Integer stock; // 可售库存
    private Integer lockedStock; //预占库存（下单未支付）
    private String image; // SKU 图片地址
    private Integer status; // 状态：0->禁售；1->可售
    private Integer deletedFlag; // 删除标志：0->未删除；1->已删除
}
