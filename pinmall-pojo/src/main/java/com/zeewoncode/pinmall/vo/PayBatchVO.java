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

    private List<PayVO> payments;
    private BigDecimal totalPaidAmount;
}
