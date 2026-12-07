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
    private Long id;
    private String nickname;
    private String avatar;
    private Integer rating;
    private String content;
    private List<String> images;
    private Long spuId;
    private String spuTitle;
    private String spuMainImage;
    private String specs;
    private LocalDateTime createdAt;

}
