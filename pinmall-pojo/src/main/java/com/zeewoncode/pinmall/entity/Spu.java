package com.zeewoncode.pinmall.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Spu implements Serializable {

    private Long id;
    private Long merchantId;
    private Long categoryId;
    private String title;
    private String subtitle;
    private String mainImage;
    private String images;
    private String details;
    private Integer freeShipping;
    private BigDecimal shippingFee;
    private Integer sales;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer deletedFlag;
}
