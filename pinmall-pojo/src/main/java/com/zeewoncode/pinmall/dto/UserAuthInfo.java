package com.zeewoncode.pinmall.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 用户鉴权缓存对象：只缓存鉴权需要的字段，不缓存密码等敏感信息。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserAuthInfo implements Serializable {

    /** 用户 ID */
    private Long id;
    /** 用户类型 */
    private Integer userType;
    /** 账号状态 */
    private Integer status;
    /** 是否已删除 */
    private Integer deletedFlag;
}
