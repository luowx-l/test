package com.shiguang.takeout.common;

import lombok.Data;

import java.io.Serializable;

/**
 * 统一响应结果
 *
 * 约定（与 ResultCode 一一对应）：
 *   code = 200   成功
 *   code = 400   参数错误
 *   code = 401   未登录 / 登录已失效，前端据此跳回登录页
 *   code = 4001  登录失败（账号不存在、密码错误、锁定、禁用）
 *   code = 500   服务器内部错误
 *
 * 为什么要统一？前端只需要判断 code，不用为每个接口写一套错误处理。
 */
@Data
public class Result<T> implements Serializable {

    private Integer code;
    private String msg;
    private T data;

    /** 成功，无数据 */
    public static <T> Result<T> success() {
        return build(ResultCode.SUCCESS, ResultCode.SUCCESS.getMsg(), null);
    }

    /** 成功，带数据 */
    public static <T> Result<T> success(T data) {
        return build(ResultCode.SUCCESS, ResultCode.SUCCESS.getMsg(), data);
    }

    /** 成功，自定义提示语 */
    public static <T> Result<T> success(String msg, T data) {
        return build(ResultCode.SUCCESS, msg, data);
    }

    /** 失败，用枚举自带的提示语 */
    public static <T> Result<T> error(ResultCode resultCode) {
        return build(resultCode, resultCode.getMsg(), null);
    }

    /** 失败，枚举定状态码 + 自定义提示语（最常用） */
    public static <T> Result<T> error(ResultCode resultCode, String msg) {
        return build(resultCode, msg, null);
    }

    /** 失败，直接给状态码（拦截器里用，不方便引枚举时） */
    public static <T> Result<T> error(Integer code, String msg) {
        Result<T> r = new Result<>();
        r.code = code;
        r.msg = msg;
        return r;
    }

    /** 失败，默认按参数错误处理 */
    public static <T> Result<T> error(String msg) {
        return build(ResultCode.PARAM_ERROR, msg, null);
    }

    private static <T> Result<T> build(ResultCode resultCode, String msg, T data) {
        Result<T> r = new Result<>();
        r.code = resultCode.getCode();
        r.msg = msg;
        r.data = data;
        return r;
    }
}