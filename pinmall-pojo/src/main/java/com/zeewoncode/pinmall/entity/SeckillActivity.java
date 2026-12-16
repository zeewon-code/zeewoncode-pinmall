package com.zeewoncode.pinmall.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 秒杀活动
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SeckillActivity implements Serializable {

    /** 主键 ID */
    private Long id;
    /** 商家 ID */
    private Long merchantId;
    /** 活动标题 */
    private String title;
    /** 活动开始时间 */
    private LocalDateTime startTime;
    /** 活动结束时间 */
    private LocalDateTime endTime;
    /** 活动状态 */
    private Integer status;
    /**
     * 0 正常，1 商家已删除（逻辑删除，历史订单退款仍需要回查活动与秒杀商品）
     */
    private Integer deletedFlag;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
