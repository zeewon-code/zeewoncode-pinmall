package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 优惠券领取结果展示对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CouponClaimVO implements Serializable {

    /** 领取到的用户优惠券 ID */
    private Long userCouponId;

}
