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
public class MerchantVO implements Serializable {

    private Long id;
    private Long userId;
    private String shopName;
    private String logo;
    private Integer status;
    private Integer auditStatus;
    private String auditRemark;
    private LocalDateTime auditedAt;

}
