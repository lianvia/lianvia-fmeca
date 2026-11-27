package com.fmeca.common.exception;

import lombok.Getter;

/**
 * 业务异常。全局异常处理器捕获后返回 HTTP 200 + code。
 */
@Getter
public class BizException extends RuntimeException {

    private final String code;

    public BizException(String code, String message) {
        super(message);
        this.code = code;
    }

    public BizException(String message) {
        this("BIZ_ERROR", message);
    }
}
