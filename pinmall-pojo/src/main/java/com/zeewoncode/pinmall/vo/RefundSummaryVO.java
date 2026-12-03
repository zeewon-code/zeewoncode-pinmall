package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundSummaryVO {
    private Long totalCount;
    private BigDecimal totalAmount;
    private Long pendingCount;
    private Long returnCount;
    private Long returnInProgressCount;
    private Long returnCompletedCount;
}
