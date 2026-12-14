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

    private Long id;
    private Integer userType;
    private Integer status;
    private Integer deletedFlag;
}
