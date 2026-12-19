package com.esmile.shop.enums;

/**
 * @Description 业务错误码（统一在此定义，禁止散落裸字符串）
 * @Date 11/29/2026
 * @Created by nisran
 */
public enum ErrorCode {
    USER_NOT_FOUND,
    PRODUCT_NOT_FOUND,
    ANNOUNCEMENT_NOT_FOUND,
    OUT_OF_STOCK,
    LOCK_BUSY,
    RATE_LIMITED,
    VALIDATION_FAILED,
    INVALID_REQUEST,
    INTERNAL_ERROR
}
