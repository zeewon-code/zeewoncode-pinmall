package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 秒杀结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SeckillResultVO implements Serializable {

    public static final String QUEUED = "QUEUED";
    public static final String SUCCESS = "SUCCESS";
    public static final String FAILED = "FAILED";
    public static final String SOLD_OUT = "SOLD_OUT";

    private String requestId;
    private String status;
    private Long orderId;
    private String failReason;
    private Long userId;

    public static SeckillResultVO queued(String requestId) {
        return SeckillResultVO.builder()
                .requestId(requestId)
                .status(QUEUED)
                .build();
    }
}
