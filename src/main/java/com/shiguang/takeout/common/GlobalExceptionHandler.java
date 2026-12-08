package com.shiguang.takeout.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * 全局异常处理
 *
 * 所有异常在这里被「翻译」成统一格式的 Result，Controller 里不用写一行 try-catch：
 *   1. BusinessException        —— 业务规则不满足，状态码由异常自带（400 / 4001 …）
 *   2. 参数校验异常              —— @Valid 不通过（用户名为空、密码为空），统一 400
 *   3. 请求体解析异常            —— JSON 格式错、字段类型不对，统一 400
 *   4. DuplicateKeyException    —— 数据库唯一索引冲突（并发注册同一账号），400
 *   5. 其它 Throwable           —— 兜底，500，日志里保留完整堆栈
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 业务异常：状态码用异常自带的，消息直接返回给前端 */
    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusiness(BusinessException e) {
        log.warn("业务异常 code={} msg={}", e.getCode(), e.getMessage());
        return Result.error(e.getCode(), e.getMessage());
    }

    /** 参数校验失败：取出第一条校验消息，比如「请输入账号」 */
    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public Result<Void> handleValid(Exception e) {
        String msg = ResultCode.PARAM_ERROR.getMsg();
        if (e instanceof MethodArgumentNotValidException ex && ex.getBindingResult().getFieldError() != null) {
            msg = ex.getBindingResult().getFieldError().getDefaultMessage();
        } else if (e instanceof BindException ex && ex.getFieldError() != null) {
            msg = ex.getFieldError().getDefaultMessage();
        }
        return Result.error(ResultCode.PARAM_ERROR, msg);
    }

    /** 请求体不是合法 JSON，或者字段类型对不上（比如 id 传了字母） */
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public Result<Void> handleBadRequest(Exception e) {
        log.warn("请求参数解析失败: {}", e.getMessage());
        return Result.error(ResultCode.PARAM_ERROR, "请求参数格式不正确");
    }

    /** 唯一索引冲突：并发注册同一账号时，第二条 insert 会走到这里 */
    @ExceptionHandler(DuplicateKeyException.class)
    public Result<Void> handleDuplicate(DuplicateKeyException e) {
        log.warn("唯一约束冲突: {}", e.getMessage());
        return Result.error(ResultCode.PARAM_ERROR, "该账号已存在，请更换");
    }

    /** 兜底：任何没预料到的异常，对外只给一句话，细节留在日志里 */
    @ExceptionHandler(Throwable.class)
    public Result<Void> handleOther(Throwable e) {
        log.error("系统异常", e);
        return Result.error(ResultCode.ERROR, "服务器开小差了，请稍后再试");
    }
}