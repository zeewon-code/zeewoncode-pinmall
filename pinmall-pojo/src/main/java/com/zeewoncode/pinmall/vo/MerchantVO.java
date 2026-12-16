package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 商家信息展示对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MerchantVO implements Serializable {

    /** 商家 ID */
    private Long id;
    /** 关联用户 ID */
    private Long userId;
    /** 店铺名称 */
    private String shopName;
    /** 店铺 Logo 地址 */
    private String logo;
    /** 入驻审核状态 */
    private Integer auditStatus;
    /** 审核备注 */
    private String auditRemark;
    /** 审核时间 */
    private LocalDateTime auditedAt;

}
