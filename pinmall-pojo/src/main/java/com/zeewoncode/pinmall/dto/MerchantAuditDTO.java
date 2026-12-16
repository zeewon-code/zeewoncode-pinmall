package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 商家入驻审核请求参数
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MerchantAuditDTO implements Serializable {

    /** 审核备注 */
    @Size(max = 255, message = "审核备注不能超过255个字符")
    private String remark;
}
