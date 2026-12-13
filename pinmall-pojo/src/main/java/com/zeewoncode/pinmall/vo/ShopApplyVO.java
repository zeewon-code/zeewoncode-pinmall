package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopApplyVO implements Serializable {

    private Long merchantId;
    private String shopName;
    private Integer status;
    private Integer auditStatus; // 0待审核 1已通过 2已拒绝
    private String auditRemark;
    private LocalDateTime auditedAt;

}
