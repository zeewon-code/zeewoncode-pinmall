package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundDashboardVO {
    private Long totalRefundCount;
    private BigDecimal totalRefundAmount;
    private Long pendingRefundCount;
    private Long returnRefundCount;
    private Long returnInProgressCount;
    private Long returnCompletedCount;
    private List<RefundTrendItem> trend;
    private List<RefundStatusDist> statusDist;
    private List<MerchantRefundRank> merchantRank;
}
