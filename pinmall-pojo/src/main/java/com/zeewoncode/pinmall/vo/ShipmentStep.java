package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 物流轨迹节点展示对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShipmentStep implements Serializable {

    /** 轨迹发生时间 */
    private LocalDateTime time;
    /** 轨迹描述 */
    private String desc;
    /** 物流状态 */
    private Integer status;
}
