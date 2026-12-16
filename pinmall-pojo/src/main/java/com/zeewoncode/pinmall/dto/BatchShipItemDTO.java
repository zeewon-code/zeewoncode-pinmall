package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 批量发货明细请求参数：单个订单的发货信息
 */
@Data
public class BatchShipItemDTO {

    /** 待发货订单 ID */
    @NotNull(message = "订单ID不能为空")
    private Long orderId;

    /** 快递公司 */
    @NotBlank(message = "快递公司不能为空")
    private String carrier;

    /** 运单号 */
    @NotBlank(message = "运单号不能为空")
    @Pattern(regexp = "^[A-Za-z0-9-]{6,40}$", message = "运单号格式不正确")
    private String trackingNo;
}
