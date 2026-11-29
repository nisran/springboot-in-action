package com.esmile.shop.exception;

import com.esmile.shop.enums.ErrorCode;
import org.springframework.http.HttpStatus;

/**
 * @Description 业务异常：ErrorCode + message + HTTP 状态码
 * @Date 11/29/2026
 * @Created by nisran
 */
public class BizException extends RuntimeException {

    private final ErrorCode code;
    private final HttpStatus status;

    public BizException(ErrorCode code, String message) {
        this(code, message, HttpStatus.BAD_REQUEST);
    }

    public BizException(ErrorCode code, String message, HttpStatus status) {
        super(message);
        this.code = code;
        this.status = status;
    }

    public String getCode() {
        return code.name();
    }

    public HttpStatus getStatus() {
        return status;
    }
}
