package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 余额充值请求类
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class BalanceRechargeDTO {

    @NotNull(message = "充值金额不能为空")
    @DecimalMin(value = "0.01", message = "充值金额必须大于0")
    @DecimalMax(value = "999999.99", message = "单次充值金额不能超过999999.99")
    @Digits(integer = 6, fraction = 2, message = "充值金额最多保留两位小数")
    private BigDecimal amount; // 充值金额
}
