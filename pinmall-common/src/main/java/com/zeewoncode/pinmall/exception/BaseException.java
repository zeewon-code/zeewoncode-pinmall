package com.zeewoncode.pinmall.exception;

import com.zeewoncode.pinmall.constant.ErrorCode;
import lombok.Getter;

/**
 * 业务异常：携带业务错误码与错误提示，由全局异常处理器统一转换为响应结果
 */
@Getter
public class BaseException extends RuntimeException {

    /** 业务错误码 */
    private final int code;

    /**
     * 使用错误码构造业务异常，异常信息取错误码自带的提示
     *
     * @param errorCode 业务错误码
     */
    public BaseException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.code = errorCode.getCode();
    }

    /**
     * 使用错误码与自定义异常信息构造业务异常
     *
     * @param errorCode 业务错误码
     * @param message   自定义异常信息，覆盖错误码的默认提示
     */
    public BaseException(ErrorCode errorCode, String message) {
        super(message);
        this.code = errorCode.getCode();
    }
}