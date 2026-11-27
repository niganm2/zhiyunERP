package com.zhiyun.erp.common.exception;

import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.common.api.ResultCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.NoHandlerFoundException;

import java.util.stream.Collectors;

/**
 * 全局异常处理。业务服务通过 scanBasePackages = "com.zhiyun.erp" 自动生效。
 * <p>
 * 所有 handler 统一返回 HTTP 200 + body.code 区分业务状态码，
 * 保持前端只看 body.code 的既有契约；如需用 HTTP 状态码区分（400/404/405 等），
 * 可在各 handler 上追加 @ResponseStatus 注解，当前版本暂不改以避免破坏现有客户端。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public Result<Void> handleValidException(BindException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        return Result.fail(ResultCode.BAD_REQUEST, message);
    }

    /**
     * 缺少 @RequestParam(required=true) 的必填参数。
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public Result<Void> handleMissingParam(MissingServletRequestParameterException e) {
        log.warn("缺少必填参数: {}", e.getParameterName());
        return Result.fail(ResultCode.BAD_REQUEST, "缺少必填参数: " + e.getParameterName());
    }

    /**
     * 请求方法不支持（如对 GET 接口发 POST）。
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public Result<Void> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        log.warn("请求方法不支持: {}", e.getMethod());
        return Result.fail(ResultCode.BAD_REQUEST, "请求方法 " + e.getMethod() + " 不被支持");
    }

    /**
     * Media 类型不支持（如接口只接受 application/json，客户端传了 application/xml）。
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public Result<Void> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException e) {
        log.warn("Media 类型不支持: {}", e.getContentType());
        return Result.fail(ResultCode.BAD_REQUEST,
                "请求 Content-Type " + e.getContentType() + " 不被支持");
    }

    /**
     * 404 路径不存在。
     * <p>
     * Spring Boot 默认将不存在的路径 forward 到 error controller，不会抛出
     * {@link NoHandlerFoundException}，因此此 handler 在默认配置下不会生效。
     * 如需启用，需在各服务 application.yml 中配置：
     * <pre>
     * spring.mvc.throw-exception-if-no-handler-found: true
     * spring.web.resources.add-mappings: false
     * </pre>
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    public Result<Void> handleNoHandlerFound(NoHandlerFoundException e) {
        log.warn("路径不存在: {}", e.getRequestURL());
        return Result.fail(ResultCode.NOT_FOUND, "路径不存在: " + e.getRequestURL());
    }

    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusinessException(BusinessException e) {
        // 业务规则拒绝属于可预期结果，按 warn 记录，避免污染 error 日志
        log.warn("业务异常: code={}, message={}", e.getResultCode().getCode(), e.getMessage());
        return Result.fail(e.getResultCode(), e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public Result<Void> handleIllegalArgument(IllegalArgumentException e) {
        log.warn("参数校验失败: {}", e.getMessage());
        return Result.fail(ResultCode.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e) {
        log.error("系统异常", e);
        return Result.fail(ResultCode.ERROR, "系统繁忙，请稍后重试");
    }
}
