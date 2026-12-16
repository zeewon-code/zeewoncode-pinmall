package com.zeewoncode.pinmall.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 拼团取消请求参数
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GrouponCancelDTO implements Serializable {

    /** 拼团实例 ID */
    private Long instanceId;
    /** 发起取消操作的角色 */
    private Integer role;

}
