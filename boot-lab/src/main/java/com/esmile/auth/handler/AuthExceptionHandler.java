package com.esmile.auth.handler;

import com.esmile.auth.support.AuthApiException;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * auth 专属 advice（不扩 shop GlobalExceptionHandler 的包范围）；输出与业务错误同形 {code,message}。
 */
@RestControllerAdvice(basePackages = "com.esmile.auth")
public class AuthExceptionHandler {

    @ExceptionHandler(AuthApiException.class)
    public ResponseEntity<Map<String, String>> onAuthApi(AuthApiException e) {
        return ResponseEntity.status(e.getStatus())
                .body(Map.of("code", e.getCode().name(), "message", e.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> onValidation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(fe -> fe.getField() + " " + fe.getDefaultMessage())
                .orElse("参数校验失败");
        return ResponseEntity.badRequest()
                .body(Map.of("code", "VALIDATION_FAILED", "message", message));
    }
}
