package com.zeewoncode.pinmall.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * 参与拼团请求参数
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class GrouponJoinDTO implements Serializable {

    /** 收货地址 ID */
    @NotNull(message = "地址ID不能为空")
    private Long addressId;
    /** 参团购买数量 */
    @NotNull(message = "数量不能为空")
    private Integer quantity;
}
