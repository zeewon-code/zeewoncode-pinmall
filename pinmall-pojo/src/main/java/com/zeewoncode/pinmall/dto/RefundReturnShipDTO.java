package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 退款退货物流信息回填请求参数
 */
@Data
public class RefundReturnShipDTO {

    /** 退货快递公司 */
    @NotBlank(message = "快递公司不能为空")
    private String carrier;

    /** 退货运单号 */
    @NotBlank(message = "运单号不能为空")
    @Pattern(regexp = "^[A-Za-z0-9-]{6,40}$", message = "运单号格式不正确")
    private String trackingNo;
}
