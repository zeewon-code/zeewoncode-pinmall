package com.zeewoncode.pinmall.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品 SPU 实体，对应 spu 表
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Spu implements Serializable {

    /** 主键 ID */
    private Long id;
    /** 商家 ID */
    private Long merchantId;
    /** 分类 ID */
    private Long categoryId;
    /** 商品标题 */
    private String title;
    /** 商品副标题 */
    private String subtitle;
    /** 主图 URL */
    private String mainImage;
    /** 图集（JSON 数组） */
    private String images;
    /** 图文详情（富文本/JSON） */
    private String details;
    /** 是否包邮 */
    private Integer freeShipping;
    /** 运费（元） */
    private BigDecimal shippingFee;
    /** 销量 */
    private Integer sales;
    /** 商品状态 */
    private Integer status;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
    /** 逻辑删除标记：0 未删除，1 已删除 */
    private Integer deletedFlag;
}
