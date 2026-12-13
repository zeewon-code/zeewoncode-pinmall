package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MerchantAuditDTO implements Serializable {

    @Size(max = 255, message = "审核备注不能超过255个字符")
    private String remark;
}
