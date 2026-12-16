package com.zeewoncode.pinmall.result;

import lombok.Builder;
import lombok.Data;

import java.io.Serializable;

/**
 * 评价创建结果：返回新生成的评价 ID
 */
@Data
@Builder
public class ReviewCreateResult implements Serializable {

    private Long reviewId;  // 评价ID
}
