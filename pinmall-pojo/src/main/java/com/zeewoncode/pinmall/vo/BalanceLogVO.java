package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 余额流水视图类
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BalanceLogVO implements Serializable {

    /** 余额流水 ID */
    private Long id;
    /** 流水类型 */
    private Integer type;
    /** 流水类型文案 */
    private String typeText;
    /** 变动金额（元） */
    private BigDecimal amount;
    /** 变动后余额（元） */
    private BigDecimal balanceAfter;
    /** 备注 */
    private String remark;
    /** 流水创建时间 */
    private LocalDateTime createdAt;
}
