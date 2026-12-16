package com.zeewoncode.pinmall.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 收货人信息实体，对应 receiver 表
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class Receiver implements Serializable {

    /** 收货人姓名 */
    private String name;
    /** 收货人手机号 */
    private String phone;
    /** 收货地址 */
    private String address;
}
