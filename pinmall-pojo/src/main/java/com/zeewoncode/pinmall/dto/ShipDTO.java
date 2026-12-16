package com.zeewoncode.pinmall.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 订单发货请求参数
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ShipDTO implements Serializable {

    /** 运单号 */
    private String trackingNo;
    /** 快递公司 */
    private String carrier;
}
