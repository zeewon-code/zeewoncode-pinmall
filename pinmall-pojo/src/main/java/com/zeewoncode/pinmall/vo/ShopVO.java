package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * C端店铺展示
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShopVO implements Serializable {

    /** 店铺 ID */
    private Long id;
    /** 关联用户 ID */
    private Long userId;
    /** 店铺名称 */
    private String shopName;
    /** 店铺 Logo 地址 */
    private String logo;
    /** 在售商品数量 */
    private Integer productCount;
    /** 开店时间 */
    private LocalDateTime createdAt;
}
