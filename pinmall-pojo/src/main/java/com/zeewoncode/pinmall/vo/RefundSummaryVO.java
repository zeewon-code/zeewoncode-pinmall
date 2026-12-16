package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 退款汇总统计展示对象
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundSummaryVO {
    /** 累计退款单数 */
    private Long totalCount;
    /** 累计退款金额（元） */
    private BigDecimal totalAmount;
    /** 待处理退款单数 */
    private Long pendingCount;
    /** 退货退款单数 */
    private Long returnCount;
    /** 退货进行中的退款单数 */
    private Long returnInProgressCount;
    /** 退货完成的退款单数 */
    private Long returnCompletedCount;
}
