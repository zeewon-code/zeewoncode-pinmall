package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 批量支付订单请求参数
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderPayBatchDTO implements Serializable {

    /** 待支付的订单 ID 列表 */
    @NotEmpty(message = "订单不能为空")
    private List<Long> orderIds;
}
