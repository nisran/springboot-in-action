package com.esmile.auth.controller.dto;

import jakarta.validation.constraints.NotBlank;

/** 刷新/登出请求体：RT 走 body（Q7 2026-12-08 修订，PRD §8.2/§8.4）。 */
public record RefreshRequest(
        @NotBlank String refreshToken) {
}
