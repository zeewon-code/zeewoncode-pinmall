package com.zeewoncode.pinmall.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 拼团规则实体类
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GrouponDefine implements Serializable {

    private Long id; // 主键 ID
    private Long skuId; // 参与拼团的 SKU ID
    private Long spuId; // 参与拼团的商品 ID
    private BigDecimal groupPrice; // 拼团价（元）
    private Integer targetCount; // 成团所需人数
    private Integer expireHours; // 成团时限
    private LocalDateTime startTime; // 活动开始时间
    private LocalDateTime endTime; // 活动结束时间
    private Integer status; // 1.启用 2.禁用
    private LocalDateTime createdAt; // 创建时间
}
