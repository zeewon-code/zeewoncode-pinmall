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

    private Long id;
    private Long merchantId;
    private String title;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer status;
    /**
     * 0 正常，1 商家已删除（逻辑删除，历史订单退款仍需要回查活动与秒杀商品）
     */
    private Integer deletedFlag;
    private LocalDateTime createdAt;
}
