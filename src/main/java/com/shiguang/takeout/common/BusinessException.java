package com.shiguang.takeout.common;

/**
 * 业务异常
 *
 * 用法：service 层发现业务规则不满足时直接 throw，
 * 由 GlobalExceptionHandler 统一转成 Result，业务代码里不写 try-catch。
 *
 * 异常自带状态码：
 *   new BusinessException("手机号格式不正确")                        → code 400（参数类）
 *   new BusinessException(ResultCode.LOGIN_FAILED, "账号或密码错误")  → code 4001（登录失败）
 */
public class BusinessException extends RuntimeException {

    /** 对应的响应状态码，默认 400 */
    private final int code;

    /** 参数错误类（400） */
    public BusinessException(String message) {
        super(message);
        this.code = ResultCode.PARAM_ERROR.getCode();
    }

    /** 指定状态码，比如登录失败用 ResultCode.LOGIN_FAILED */
    public BusinessException(ResultCode resultCode, String message) {
        super(message);
        this.code = resultCode.getCode();
    }

    public int getCode() {
        return code;
    }
}