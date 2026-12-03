package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 提交订单结果（按店铺拆单）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderCreateBatchVO implements Serializable {

    private String tradeNo; // 本次结算批次号
    private List<OrderCreateVO> orders; // 按店铺拆出的子订单
    private BigDecimal totalPayableAmount; // 所有子订单应付合计
}
