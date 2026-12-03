package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

@Data
public class RefundRejectDTO implements Serializable {

    @Size(max = 255, message = "拒绝原因不能超过255个字符")
    private String rejectReason;
}
