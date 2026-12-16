package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.io.Serializable;

/**
 * 店铺入驻申请请求参数
 */
@AllArgsConstructor
@Builder
@Data
@NoArgsConstructor
public class ShopApplyDTO implements Serializable {

    /** 申请的店铺名称 */
    @NotBlank(message = "店铺名称不能为空")
    @Size(min = 1, max = 10, message = "店铺名称长度需在1-10字符之间")
    @Pattern(regexp = "^\\S+$", message = "昵称不能包含任何空白字符")
    private String shopName;
    /** 店铺 Logo 图片地址 */
    @Pattern(
            regexp = "^(https?://|/uploads/)\\S+$",
            message = "图片地址格式不合法"
    )
    @NotBlank(message = "店铺头像不能为空")
    private String logo;
}
