package com.zeewoncode.pinmall.mapper.po;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户与拼团团实例的关联引用，记录参与角色和加入时间
 */
@Data
public class InstanceRef {

    /** 拼团实例 ID */
    private Long instanceId;
    private Integer role; // 角色 1:团长（我发起的拼团） 2:参与者（我参加的拼团）
    private LocalDateTime joinTime;  //排序基准
}
