package com.zeewoncode.pinmall.result;

import com.zeewoncode.pinmall.constant.ErrorCode;
import lombok.Data;

import java.io.Serializable;

/**
 * 统一响应结果封装：包含业务状态码、提示信息与业务数据
 */
@Data
public class Result<T> implements Serializable {

    /** 业务状态码 */
    private int code;
    /** 提示信息 */
    private String msg;
    /** 业务数据 */
    private T data;

    /**
     * 构建携带业务数据的成功响应
     *
     * @param data 业务数据
     * @return 成功响应结果
     */
    public static <T> Result<T> success(T data) {
        return build(ErrorCode.SUCCESS.getCode(), ErrorCode.SUCCESS.getMessage(), data);
    }

    /**
     * 构建不带业务数据的成功响应
     *
     * @return 数据为空的成功响应结果
     */
    public static <T> Result<T> success() {
        return build(ErrorCode.SUCCESS.getCode(), ErrorCode.SUCCESS.getMessage(), null);
    }

    /**
     * 构建失败响应，提示信息取错误码自带的描述
     *
     * @param errorCode 业务错误码
     * @return 失败响应结果
     */
    public static <T> Result<T> error(ErrorCode errorCode) {
        return build(errorCode.getCode(), errorCode.getMessage(), null);
    }

    /**
     * 构建失败响应，使用自定义提示信息覆盖错误码默认描述
     *
     * @param errorCode 业务错误码
     * @param msg       自定义提示信息
     * @return 失败响应结果
     */
    public static <T> Result<T> error(ErrorCode errorCode, String msg) {
        return build(errorCode.getCode(), msg, null);
    }

    /**
     * 构建失败响应，直接指定状态码与提示信息
     *
     * @param code 状态码
     * @param msg  提示信息
     * @return 失败响应结果
     */
    public static <T> Result<T> error(int code, String msg) {
        return build(code, msg, null);
    }

    /**
     * 组装响应结果的统一入口
     *
     * @param code 状态码
     * @param msg  提示信息
     * @param data 业务数据
     * @return 响应结果
     */
    private static <T> Result<T> build(int code, String msg, T data) {
        Result<T> result = new Result<>();
        result.code = code;
        result.msg = msg;
        result.data = data;
        return result;
    }
}