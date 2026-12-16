package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 参与拼团结果展示对象
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class GrouponJoinVO implements Serializable {

    /** 拼团实例 ID */
    private Long instanceId;
    /** 当前参团人数 */
    private Integer currentCount;
    /** 成团所需人数 */
    private Integer targetCount;
    /** 拼团状态 */
    private Integer groupStatus;
    /** 订单编号 */
    private String orderNo;
}
