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

    private Long id;
    private Integer type;
    private String typeText;
    private BigDecimal amount;
    private BigDecimal balanceAfter;
    private String remark;
    private LocalDateTime createdAt;
}
