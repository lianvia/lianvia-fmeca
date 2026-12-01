package com.fmeca.framework.web;

import com.fmeca.framework.validation.ValidationException;
import com.fmeca.framework.validation.Violation;
import com.fmeca.common.api.Result;
import com.fmeca.common.exception.BizException;
import com.fmeca.common.exception.IllegalTransitionException;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 全局异常处理器。
 * - BizException → 200 + code（前端按 code 提示）
 * - 参数校验失败 → 400 + field/message 列表（放在 data）
 * - 未捕获异常 → 500，不向前端泄露堆栈
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BizException.class)
    public Result<Void> handleBiz(BizException e) {
        log.warn("业务异常: code={}, msg={}", e.getCode(), e.getMessage());
        return Result.error(e.getCode(), e.getMessage());
    }

    /** 非法状态流转（M2-08）：前置状态不允许该动作，按 400 返回 */
    @ExceptionHandler(IllegalTransitionException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> handleIllegalTransition(IllegalTransitionException e) {
        log.warn("非法状态流转: {}", e.getMessage());
        return Result.error("ILLEGAL_TRANSITION", e.getMessage());
    }

    /** 业务校验未通过：返回全部违规项（前端逐条标红），HTTP 仍为 200 */
    @ExceptionHandler(ValidationException.class)
    public Result<List<Violation>> handleValidation(ValidationException e) {
        log.warn("校验未通过: {}", e.getViolations());
        return Result.error("VALIDATION_FAILED", e.getMessage(), e.getViolations());
    }

    /** 未登录 */
    @ExceptionHandler(NotLoginException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public Result<Void> handleNotLogin(NotLoginException e) {
        log.warn("未登录访问: {}", e.getMessage());
        return Result.error("NOT_LOGIN", "未登录或登录已过期");
    }

    /** 无权限 */
    @ExceptionHandler(NotPermissionException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public Result<Void> handleNotPermission(NotPermissionException e) {
        log.warn("无权限访问: {}", e.getMessage());
        return Result.error("NO_PERMISSION", "无权限访问");
    }

    /** @RequestBody + @Valid 校验失败 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<List<Map<String, String>>> handleValid(MethodArgumentNotValidException e) {
        return validationErrors(e.getBindingResult());
    }

    /** 表单/查询对象绑定校验失败 */
    @ExceptionHandler(BindException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<List<Map<String, String>>> handleBind(BindException e) {
        return validationErrors(e.getBindingResult());
    }

    /** 请求体不是合法 JSON 或字段类型不匹配 */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> handleNotReadable(HttpMessageNotReadableException e) {
        log.warn("请求体解析失败: {}", e.getMessage());
        return Result.error("BAD_REQUEST_BODY", "请求体格式错误");
    }

    /** 接口不存在（路由写错 / 只读资源没有对应写入口） */
    @ExceptionHandler(NoResourceFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Result<Void> handleNotFound(NoResourceFoundException e) {
        log.warn("接口不存在: {} {}", e.getHttpMethod(), e.getResourcePath());
        return Result.error("API_NOT_FOUND", "接口不存在：" + e.getResourcePath());
    }

    /** HTTP 方法不支持 */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    @ResponseStatus(HttpStatus.METHOD_NOT_ALLOWED)
    public Result<Void> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        log.warn("请求方法不支持: {}", e.getMessage());
        return Result.error("METHOD_NOT_ALLOWED", "请求方法不支持：" + e.getMethod());
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Result<Void> handleOther(HttpServletRequest req, Exception e) {
        log.error("未捕获异常, uri={}", req.getRequestURI(), e);
        return Result.error("SYSTEM_ERROR", "系统异常，请联系管理员");
    }

    private Result<List<Map<String, String>>> validationErrors(BindingResult bindingResult) {
        List<Map<String, String>> errors = new ArrayList<>();
        for (FieldError fe : bindingResult.getFieldErrors()) {
            Map<String, String> item = new LinkedHashMap<>();
            item.put("field", fe.getField());
            item.put("message", fe.getDefaultMessage());
            errors.add(item);
        }
        log.warn("参数校验失败: {}", errors);
        return Result.error("VALIDATE_FAIL", "参数校验失败", errors);
    }
}
