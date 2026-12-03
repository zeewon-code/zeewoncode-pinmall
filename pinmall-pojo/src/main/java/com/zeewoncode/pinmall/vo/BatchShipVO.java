package com.zeewoncode.pinmall.vo;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class BatchShipVO {
    private Integer successCount;
    private List<Long> orderIds;
}
