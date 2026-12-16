package com.zeewoncode.pinmall.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.Map;

/**
 * 评价统计信息：评分均值、评价总数与评分分布
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ReviewStat implements Serializable {

    private Double avgRating; // 平均评分
    private Integer total; // 评价总数
    private Map<String, Long> ratingDist; // 评分分布  { "5": 30, "4": 3, "3": 1, "2": 1, "1": 1 }
}
