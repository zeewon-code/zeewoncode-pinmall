package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 评价展示对象
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ReviewVO implements Serializable {
    /** 评价 ID */
    private Long id;
    /** 评价用户昵称 */
    private String nickname;
    /** 评价用户头像 */
    private String avatar;
    /** 评分 */
    private Integer rating;
    /** 评价内容 */
    private String content;
    /** 评价图片列表 */
    private List<String> images;
    /** 商品 SPU ID */
    private Long spuId;
    /** 商品标题 */
    private String spuTitle;
    /** 商品主图地址 */
    private String spuMainImage;
    /** 规格描述 */
    private String specs;
    /** 评价时间 */
    private LocalDateTime createdAt;

}
