package com.zeewoncode.pinmall.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 发起拼团请求参数
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class GrouponInitiateDTO implements Serializable {

    /** 收货地址 ID */
    private Long addressId;
    /** 拼团活动定义 ID */
    private Long defineId;
    /** 开团购买数量 */
    private Integer quantity;
}
