package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class RefundItemDTO {

    @NotNull(message = "订单明细ID不能为空")
    private Long orderItemId;

    @NotNull(message = "退货数量不能为空")
    @Min(value = 1, message = "退货数量至少为1")
    private Integer quantity;
}
