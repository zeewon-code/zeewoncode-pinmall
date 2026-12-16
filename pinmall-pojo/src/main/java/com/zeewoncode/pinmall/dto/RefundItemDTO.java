package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 退款商品明细请求参数
 */
@Data
public class RefundItemDTO {

    /** 申请退款的订单明细 ID */
    @NotNull(message = "订单明细ID不能为空")
    private Long orderItemId;

    /** 退货数量 */
    @NotNull(message = "退货数量不能为空")
    @Min(value = 1, message = "退货数量至少为1")
    private Integer quantity;
}
