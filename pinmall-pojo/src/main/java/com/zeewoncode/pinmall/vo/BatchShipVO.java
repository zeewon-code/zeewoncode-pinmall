package com.zeewoncode.pinmall.vo;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 批量发货结果展示对象
 */
@Data
@Builder
public class BatchShipVO {
    /** 发货成功订单数 */
    private Integer successCount;
    /** 发货成功的订单 ID 列表 */
    private List<Long> orderIds;
}
