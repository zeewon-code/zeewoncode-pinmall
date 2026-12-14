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

    private Long id;
    private Long userId;
    private String shopName;
    private String logo;
    private Integer productCount;
    private LocalDateTime createdAt;
}
