package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 管理端创建秒杀商品项
 */
@Data
public class SeckillItemCreateDTO {

    /** 商品规格（SKU）ID */
    @NotNull(message = "SKU 不能为空")
    private Long skuId;

    /** 秒杀价格（元） */
    @NotNull(message = "秒杀价不能为空")
    @DecimalMin(value = "0.01", message = "秒杀价必须大于 0")
    private BigDecimal seckillPrice;

    /** 秒杀库存数量 */
    @NotNull(message = "秒杀库存不能为空")
    @Min(value = 1, message = "秒杀库存至少为 1")
    private Integer stock;

    /** 每人限购数量 */
    private Integer perUserLimit;
}
