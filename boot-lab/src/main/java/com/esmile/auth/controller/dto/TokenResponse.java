package com.esmile.auth.controller.dto;

/** 双 token 响应（PRD §8.1）；expiresIn 单位秒。 */
public record TokenResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn) {
}
