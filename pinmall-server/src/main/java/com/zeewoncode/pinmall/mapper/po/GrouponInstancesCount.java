package com.zeewoncode.pinmall.mapper.po;

import lombok.AllArgsConstructor;
import lombok.Data;

@AllArgsConstructor
@Data
public class GrouponInstancesCount {

    private Long defineId;
    private Integer runningCount;
    private Integer successCount;
    private Integer failCount;

}
