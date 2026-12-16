package com.zeewoncode.pinmall.dto;

import com.zeewoncode.pinmall.validation.InValues;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 新增优惠券请求参数
 */
@Data
public class CouponCreateDTO implements Serializable {

    /** 优惠券名称 */
    @NotBlank(message = "券名不能为空")
    private String title;
    /** 优惠券类型 */
    @InValues(value = {1,2}, message = "券类型只能是满减或折扣")
    @NotNull
    private Integer type;
    /** 满减使用门槛金额（元） */
    @DecimalMin(value = "0", inclusive = false, message = "满减金额门槛必须大于0")
    @Digits(integer = 18, fraction = 2, message = "金额小数位最多有两位")
    private BigDecimal conditionAmount;
    /** 满减优惠金额（元） */
    @DecimalMin(value = "0", inclusive = false, message = "优惠金额必须大于0")
    @Digits(integer = 18, fraction = 2, message = "金额小数位最多有两位")
    private BigDecimal discountAmount;
    /** 折扣率，如 0.9 表示 9 折 */
    @DecimalMin(value = "0", inclusive = false, message = "折扣最低不能低于于0.1折")
    @DecimalMax(value = "0.99", message = "折扣最高不能高于9.9折")
    @Digits(integer = 1, fraction = 2, message = "折扣小数位最多有两位")
    private BigDecimal discountRate;
    /** 优惠券生效时间 */
    @NotNull(message = "优惠券生效时间不允许为空")
    private LocalDateTime validFrom;
    /** 优惠券失效时间 */
    @NotNull(message = "优惠券过期时间不允许为空")
    private LocalDateTime validTo;
    /** 优惠券发放总数量 */
    @NotNull(message = "优惠券总数不允许为空")
    @Min(value = 1, message = "优惠券总数必须大于等于1")
    private Integer total;
}
