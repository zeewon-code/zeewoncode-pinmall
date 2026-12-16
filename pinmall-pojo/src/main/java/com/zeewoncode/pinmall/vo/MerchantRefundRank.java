package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 商家退款排行项展示对象
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MerchantRefundRank {
    /** 商家 ID */
    private Long merchantId;
    /** 店铺名称 */
    private String shopName;
    /** 退款单数 */
    private Long refundCount;
    /** 退款金额（元） */
    private BigDecimal refundAmount;
}
