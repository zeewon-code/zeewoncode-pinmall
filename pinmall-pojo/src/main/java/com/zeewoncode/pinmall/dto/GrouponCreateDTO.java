package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 拼团活动创建请求参数
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class GrouponCreateDTO implements Serializable {

    /** 参与拼团的商品规格（SKU）ID */
    @NotNull(message = "商品规格不能为空")
    private Long skuId;
    /** 拼团价格（元） */
    @NotNull(message = "团购价格不能为空")
    @DecimalMin(value = "0", inclusive = false, message = "团购价格必须大于0")
    @Digits(integer = 18, fraction = 2, message = "金额小数位最多有两位")
    private BigDecimal groupPrice;
    /** 成团所需人数 */
    @NotNull(message = "成团人数不能为空")
    private Integer targetCount;
    /** 成团有效期限（小时） */
    @NotNull(message = "成团期限不能为空")
    @Min(value = 4, message = "成团期限不能少于4小时，最多为24小时")
    @Max(value = 24, message = "成团期限不能少于4小时，最多为24小时")
    private Integer expireHours;
    /** 拼团活动开始时间 */
    @NotNull(message = "拼团活动开始时间不能为空")
    private LocalDateTime startTime;
    /** 拼团活动结束时间 */
    @NotNull(message = "拼团活动结束时间不能为空")
    private LocalDateTime endTime;
}
