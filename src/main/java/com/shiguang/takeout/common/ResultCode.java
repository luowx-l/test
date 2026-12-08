package com.shiguang.takeout.common;

/**
 * 统一响应状态码
 *
 * 全项目所有接口的 code 都从这里取，不允许在业务代码里写魔法数字。
 * 前端只认这几个值，新增状态码时枚举和前端要一起改。
 *
 *   200  成功
 *   400  参数错误（字段为空、格式不对、账号已存在等）
 *   401  未登录 / 登录已失效（拦截器返回，前端据此跳登录页）
 *   4001 登录失败（账号不存在、密码错误、账号锁定、账号禁用）
 *   500  服务器内部错误（没预料到的异常）
 */
public enum ResultCode {

    SUCCESS(200, "操作成功"),
    PARAM_ERROR(400, "请求参数错误"),
    UNAUTHORIZED(401, "登录已失效，请重新登录"),
    LOGIN_FAILED(4001, "账号或密码错误"),
    ERROR(500, "服务器内部错误");

    private final int code;
    private final String msg;

    ResultCode(int code, String msg) {
        this.code = code;
        this.msg = msg;
    }

    public int getCode() {
        return code;
    }

    public String getMsg() {
        return msg;
    }
}