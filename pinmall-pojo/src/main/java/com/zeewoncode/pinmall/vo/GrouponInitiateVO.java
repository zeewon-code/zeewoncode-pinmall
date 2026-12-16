package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 发起拼团结果展示对象
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class GrouponInitiateVO implements Serializable {

    /** 拼团实例 ID */
    private Long instanceId;
    /** 拼团编号 */
    private String instanceNo;
    /** 订单编号 */
    private String orderNo;
    /** 当前参团人数 */
    private Integer currentCount;
    /** 成团所需人数 */
    private Integer targetCount;
    /** 拼团截止时间 */
    private LocalDateTime expireAt;
    /** 拼团价（元） */
    private BigDecimal groupPrice;
    /** 应付金额（元） */
    private BigDecimal payableAmount;
}
