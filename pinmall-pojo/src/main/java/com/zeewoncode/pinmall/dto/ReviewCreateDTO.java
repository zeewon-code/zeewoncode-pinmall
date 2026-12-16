package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 发表商品评价请求参数
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ReviewCreateDTO implements Serializable {

    /** 待评价的订单 ID */
    private Long orderId;
    /** 待评价的订单明细 ID */
    private Long orderItemId;
    /** 商品评分 */
    private Integer rating;
    /** 评价内容 */
    @Pattern(regexp = "^\\S+$", message = "评论内容不能包含任何空白字符")
    private String content;
    /** 评价图片地址列表 */
    private List<String> images;
}
