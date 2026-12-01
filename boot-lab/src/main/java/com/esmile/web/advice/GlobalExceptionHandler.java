package com.esmile.web.advice;

import com.esmile.shop.enums.ErrorCode;
import com.esmile.shop.exception.BizException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * @Description 全局异常处理：BizException 按自带状态；校验 400；其余 500 兜底（仅 shop 控制器，避免吞静态资源 404）
 * @Date 12/01/2026
 * @Created by nisran
 */
@Slf4j
@RestControllerAdvice(basePackages = "com.esmile.shop.controller")
public class GlobalExceptionHandler {

    @ExceptionHandler(BizException.class)
    public ResponseEntity<Map<String, String>> onBiz(BizException e) {
        return ResponseEntity.status(e.getStatus())
                .body(Map.of("code", e.getCode(), "message", e.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> onValidation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return ResponseEntity.badRequest()
                .body(Map.of("code", ErrorCode.VALIDATION_FAILED.name(), "message", message));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> onUnreadable(HttpMessageNotReadableException e) {
        return ResponseEntity.badRequest()
                .body(Map.of("code", ErrorCode.INVALID_REQUEST.name(), "message", "请求体格式错误"));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, String>> onTypeMismatch(MethodArgumentTypeMismatchException e) {
        return ResponseEntity.badRequest()
                .body(Map.of("code", ErrorCode.INVALID_REQUEST.name(),
                        "message", "参数 " + e.getName() + " 类型不匹配"));
    }

    /** 仅接 Exception，不接 Error：OOM 等错误交给容器，避免兜底处理器再分配内存 */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> onUnexpected(Exception e) {
        // 框架异常（坏 JSON/415/类型不匹配等）自带 ErrorResponse 状态，保留 4xx，不能一律 500
        if (e instanceof ErrorResponse error) {
            HttpStatusCode status = error.getStatusCode();
            if (status.is5xxServerError()) {
                log.error("框架异常", e);
            }
            String detail = error.getBody().getDetail();
            String message = detail != null ? detail : (e.getMessage() != null ? e.getMessage() : status.toString());
            String code = status.is4xxClientError() ? ErrorCode.INVALID_REQUEST.name() : ErrorCode.INTERNAL_ERROR.name();
            return ResponseEntity.status(status).body(Map.of("code", code, "message", message));
        }
        log.error("未处理异常", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("code", ErrorCode.INTERNAL_ERROR.name(), "message", "系统繁忙"));
    }
}
