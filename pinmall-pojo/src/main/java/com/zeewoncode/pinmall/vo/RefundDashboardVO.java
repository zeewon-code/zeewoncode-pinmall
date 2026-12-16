package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * 退款数据看板展示对象
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundDashboardVO {
    /** 累计退款单数 */
    private Long totalRefundCount;
    /** 累计退款金额（元） */
    private BigDecimal totalRefundAmount;
    /** 待处理退款单数 */
    private Long pendingRefundCount;
    /** 退货退款单数 */
    private Long returnRefundCount;
    /** 退货进行中的退款单数 */
    private Long returnInProgressCount;
    /** 退货完成的退款单数 */
    private Long returnCompletedCount;
    /** 退款趋势数据列表 */
    private List<RefundTrendItem> trend;
    /** 退款状态分布列表 */
    private List<RefundStatusDist> statusDist;
    /** 商家退款排行列表 */
    private List<MerchantRefundRank> merchantRank;
}
