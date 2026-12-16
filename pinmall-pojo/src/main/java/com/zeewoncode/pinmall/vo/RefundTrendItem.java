package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 退款趋势数据项展示对象
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundTrendItem {
    /** 统计日期 */
    private String date;
    /** 当日退款单数 */
    private Long count;
    /** 当日退款金额（元） */
    private BigDecimal amount;
}
