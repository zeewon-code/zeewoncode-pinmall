package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 退款审核通过请求参数
 */
@Data
public class RefundApproveDTO {

    /** 退货收货人姓名 */
    @Size(max = 64, message = "收货人不能超过64个字符")
    private String returnReceiver;

    /** 退货收货人联系电话 */
    @Size(max = 20, message = "联系电话不能超过20个字符")
    private String returnPhone;

    /** 退货收货地址 */
    @Size(max = 255, message = "退货地址不能超过255个字符")
    private String returnAddress;
}
