package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 店铺入驻申请展示对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopApplyVO implements Serializable {

    /** 商家 ID */
    private Long merchantId;
    /** 店铺名称 */
    private String shopName;
    private Boolean activated; // 是否已完成开店激活
    private Integer auditStatus; // 0待审核 1已通过 2已拒绝
    /** 审核备注 */
    private String auditRemark;
    /** 审核时间 */
    private LocalDateTime auditedAt;

}
