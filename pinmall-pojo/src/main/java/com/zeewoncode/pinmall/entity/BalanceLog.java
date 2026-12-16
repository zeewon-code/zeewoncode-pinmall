package com.zeewoncode.pinmall.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 余额流水
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BalanceLog {

    private Long id; // 主键 ID
    private Long userId; // 用户 ID
    private Integer type; // 1余额充值 2订单支付 3售后退款 4拼团退款
    private BigDecimal amount; // 正为入账，负为出账
    private BigDecimal balanceAfter; // 变动后余额
    private Integer bizType; // 1订单 2退款 3拼团
    private Long bizId; // 业务单据 ID（订单/退款/拼团实例）
    private String remark; // 备注说明
    private LocalDateTime createdAt; // 创建时间
}
