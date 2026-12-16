package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 后台拼团活动列表项展示对象
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class GrouponAdminItemVO implements Serializable {

    /** 拼团活动 ID */
    private Long id;
    /** 商品 SPU ID */
    private Long spuId;
    /** 商品 SKU ID */
    private Long skuId;
    /** 商品标题 */
    private String title;
    /** 拼团价（元） */
    private BigDecimal groupPrice;
    /** 成团人数 */
    private Integer targetCount;
    /** 活动状态 */
    private Integer status;
    /** 活动开始时间 */
    private LocalDateTime startTime;
    /** 活动结束时间 */
    private LocalDateTime endTime;
    /** 进行中的拼团数 */
    private Integer runningCount;
    /** 已成团的拼团数 */
    private Integer successCount;
    /** 拼团失败的拼团数 */
    private Integer failCount;
}
