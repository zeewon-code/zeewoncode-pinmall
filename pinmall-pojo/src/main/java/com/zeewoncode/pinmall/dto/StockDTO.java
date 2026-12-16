package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * SKU 库存设置请求参数
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StockDTO implements Serializable {

    /** SKU 库存数量 */
    @NotNull(message = "库存不能为空")
    @Min(value = 0, message = "库存不能小于0")
    private Integer stock;
}
