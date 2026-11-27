package com.zhiyun.erp.common.auth;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.common.api.ResultCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Sa-Token 认证异常转换：
 * - NotLoginException → HTTP 401 + body.code=401
 * - NotPermissionException / NotRoleException → HTTP 403 + body.code=403
 */
@Slf4j
@RestControllerAdvice
@ConditionalOnClass(NotLoginException.class)
public class SaTokenExceptionHandler {

    /**
     * 未登录或登录已过期。
     */
    @ExceptionHandler(NotLoginException.class)
    public ResponseEntity<Result<Void>> handleNotLogin(NotLoginException e) {
        log.warn("未登录访问: type={}, message={}", e.getType(), e.getMessage());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Result.fail(ResultCode.UNAUTHORIZED, "登录已失效，请重新登录"));
    }

    /**
     * 无权限 / 无角色。
     */
    @ExceptionHandler({NotPermissionException.class, NotRoleException.class})
    public ResponseEntity<Result<Void>> handleNoPermission(Exception e) {
        log.warn("权限不足: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Result.fail(ResultCode.FORBIDDEN, "没有操作权限"));
    }
}
