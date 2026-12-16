package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 退款状态分布统计项展示对象
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundStatusDist {
    /** 退款状态 */
    private Integer status;
    /** 退款状态名称 */
    private String statusName;
    /** 该状态退款单数 */
    private Long count;
    /** 该状态退款金额（元） */
    private BigDecimal amount;
}
