package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 批量支付结果
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PayBatchVO implements Serializable {

    /** 各订单支付结果列表 */
    private List<PayVO> payments;
    /** 支付金额合计（元） */
    private BigDecimal totalPaidAmount;
}
