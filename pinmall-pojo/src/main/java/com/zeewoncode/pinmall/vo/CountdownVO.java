package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 订单支付倒计时展示对象
 */
@Data
@AllArgsConstructor
@Builder
@NoArgsConstructor
public class CountdownVO implements Serializable {
    /** 订单状态 */
    private Integer status;
    /** 支付截止时间 */
    private LocalDateTime payExpireTime;

}
