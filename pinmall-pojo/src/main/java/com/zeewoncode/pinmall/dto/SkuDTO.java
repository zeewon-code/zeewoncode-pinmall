package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 新增商品规格（SKU）请求参数
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class SkuDTO implements Serializable {

    /** 规格描述，如颜色、尺码的组合 */
    @NotBlank(message = "规格不能为空")
    private String specs;
    /** 规格销售价格（元） */
    @NotNull(message = "价格不能为空")
    @DecimalMin(value = "0", inclusive = false, message = "商品规格价格必须大于0")
    @Digits(integer = 18, fraction = 2, message = "金额小数位最多有两位")
    private BigDecimal price;
    /** 规格库存数量 */
    @NotNull(message = "库存不能为空")
    @Min(value = 1, message = "库存不能小于1")
    private Integer stock;
    /** 规格图片地址 */
    private String image;
}
