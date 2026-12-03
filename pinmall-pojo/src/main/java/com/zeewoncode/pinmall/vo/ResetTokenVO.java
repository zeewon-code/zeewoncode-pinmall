package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 重置密码凭证
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResetTokenVO implements Serializable {

    /** 重置凭证，一次性使用 */
    private String resetToken;

    /** 有效期，单位秒 */
    private Integer expireIn;
}