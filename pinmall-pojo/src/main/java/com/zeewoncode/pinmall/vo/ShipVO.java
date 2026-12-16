package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 发货信息展示对象
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShipVO implements Serializable {

    /** 物流单 ID */
    private Long shipmentId;
    /** 运单号 */
    private String trackingNo;
}
