package com.zeewoncode.pinmall.mapper.po;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 拼团定义下的团实例数量统计结果，按进行中、成功、失败分类汇总
 */
@AllArgsConstructor
@Data
public class GrouponInstancesCount {

    /** 拼团定义 ID */
    private Long defineId;
    /** 进行中的团实例数量 */
    private Integer runningCount;
    /** 已成团的团实例数量 */
    private Integer successCount;
    /** 已失败的团实例数量 */
    private Integer failCount;

}
