package com.esmile.auth.support;

import org.springframework.http.HttpStatus;

/**
 * 认证/授权业务异常；由 AuthExceptionHandler 统一转 {code,message}（PRD Q10）。
 */
public class AuthApiException extends RuntimeException {

    private final HttpStatus status;
    private final AuthErrorCode code;

    public AuthApiException(HttpStatus status, AuthErrorCode code) {
        this(status, code, code.message());
    }

    public AuthApiException(HttpStatus status, AuthErrorCode code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public AuthErrorCode getCode() {
        return code;
    }
}
