package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 拼团实例展示对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GrouponInstanceVO implements Serializable {

    /** 拼团实例 ID */
    private Long instanceId;
    /** 拼团活动定义 ID */
    private Long defineId;
    /** 团长用户 ID */
    private Long leaderUserId;
    /** 团长昵称 */
    private String leaderNickname;
    /** 商品标题 */
    private String spuTitle;
    /** 拼团价（元） */
    private BigDecimal groupPrice;
    /** 当前参团人数 */
    private Integer currentCount;
    /** 成团所需人数 */
    private Integer targetCount;
    /** 距成团还差人数 */
    private Integer remainCount;
    /** 拼团状态 */
    private Integer status;
    /** 拼团截止时间 */
    private LocalDateTime expireAt;
    /** 关联订单 ID */
    private Long orderId;
    /** 关联订单编号 */
    private String orderNo;
    private Integer role; // 角色 1:团长（我发起的拼团） 2:参与者（我参加的拼团）
}
