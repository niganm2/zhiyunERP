package com.zhiyun.erp.common.exception;

import com.zhiyun.erp.common.api.ResultCode;
import lombok.Getter;

/**
 * 业务异常：表示可预期的业务规则拒绝（编码重复、并发冲突、引用了不允许删除等）。
 * 由 GlobalExceptionHandler 按携带的 ResultCode 转成对应响应码，日志级别为 warn。
 */
@Getter
public class BusinessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** 响应码，决定返回给前端的 code（409 / 404 / 400 等） */
    private final ResultCode resultCode;

    /** 响应码默认提示 */
    public BusinessException(ResultCode resultCode) {
        super(resultCode.getMessage());
        this.resultCode = resultCode;
    }

    /** 使用自定义提示，覆盖响应码默认文案 */
    public BusinessException(ResultCode resultCode, String message) {
        super(message);
        this.resultCode = resultCode;
    }
}
