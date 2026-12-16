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

    /** 排队中状态码 */
    public static final String QUEUED = "QUEUED";
    /** 抢购成功状态码 */
    public static final String SUCCESS = "SUCCESS";
    /** 抢购失败状态码 */
    public static final String FAILED = "FAILED";
    /** 已售罄状态码 */
    public static final String SOLD_OUT = "SOLD_OUT";

    /** 秒杀请求 ID */
    private String requestId;
    /** 秒杀结果状态 */
    private String status;
    /** 秒杀成功后生成的订单 ID */
    private Long orderId;
    /** 秒杀失败原因 */
    private String failReason;
    /** 参与秒杀的用户 ID */
    private Long userId;

    /**
     * 构建排队中（已受理、异步处理）的秒杀结果
     *
     * @param requestId 秒杀请求 ID
     * @return 状态为 QUEUED 的秒杀结果
     */
    public static SeckillResultVO queued(String requestId) {
        return SeckillResultVO.builder()
                .requestId(requestId)
                .status(QUEUED)
                .build();
    }
}
