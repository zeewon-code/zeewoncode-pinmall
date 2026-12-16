package com.zeewoncode.pinmall.entity;

import com.zeewoncode.pinmall.vo.OrderItemVO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单卡片信息
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderCard implements Serializable {

    private Long id; // 订单 ID
    private String orderNo; // 订单号
    private Integer status; // 订单状态
    private String statusText;  //0待付款 1待发货 2待收货 3已完成 4已取消 5已关闭
    private BigDecimal totalAmount; // 订单总金额
    private BigDecimal payableAmount;  // 应付金额
    private Boolean reviewed; // 是否已评价
    private LocalDateTime payExpireTime; // 待付款截止时间
    private String createAt; // 创建时间（格式化字符串）
    private List<OrderItemVO> items; // 订单商品项列表
}
