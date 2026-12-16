package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 订单状态分布统计项展示对象
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderStatusDist implements Serializable {

    /** 订单状态 */
    private Integer status;
    /** 该状态订单数量 */
    private Long count;
    /** 订单状态名称 */
    private String statusName;
}
