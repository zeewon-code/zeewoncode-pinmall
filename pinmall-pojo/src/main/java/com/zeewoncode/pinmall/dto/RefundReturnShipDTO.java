package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class RefundReturnShipDTO {

    @NotBlank(message = "快递公司不能为空")
    private String carrier;

    @NotBlank(message = "运单号不能为空")
    @Pattern(regexp = "^[A-Za-z0-9-]{6,40}$", message = "运单号格式不正确")
    private String trackingNo;
}
