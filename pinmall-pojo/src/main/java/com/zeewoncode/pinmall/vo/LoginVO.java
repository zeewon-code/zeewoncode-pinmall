package com.zeewoncode.pinmall.vo;

import com.zeewoncode.pinmall.entity.User;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 登录结果类
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class LoginVO implements Serializable {

    /** 登录令牌 */
    private String token;
    /** 登录用户信息 */
    private UserVO userVO;
}
