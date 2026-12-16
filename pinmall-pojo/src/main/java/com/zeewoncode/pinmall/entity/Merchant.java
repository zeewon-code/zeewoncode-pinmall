package com.zeewoncode.pinmall.entity;


import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 商家实体，对应 merchant 表
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Merchant implements Serializable {

    /** 主键 ID */
    private Long id;
    /** 关联用户 ID */
    private Long userId;
    /** 店铺名称 */
    private String shopName;
    /** 店铺 Logo URL */
    private String logo;
    /** 入驻审核状态 */
    private Integer auditStatus;
    /** 审核备注 */
    private String auditRemark;
    /** 审核时间 */
    private LocalDateTime auditedAt;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 逻辑删除标记：0 未删除，1 已删除 */
    private Integer deletedFlag;
}
