package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RefundApproveDTO {

    @Size(max = 64, message = "收货人不能超过64个字符")
    private String returnReceiver;

    @Size(max = 20, message = "联系电话不能超过20个字符")
    private String returnPhone;

    @Size(max = 255, message = "退货地址不能超过255个字符")
    private String returnAddress;
}
