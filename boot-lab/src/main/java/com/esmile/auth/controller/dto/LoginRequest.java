package com.esmile.auth.controller.dto;

import jakarta.validation.constraints.NotBlank;

/** 登录请求（PRD §8.1）。 */
public record LoginRequest(
        @NotBlank String username,
        @NotBlank String password) {
}
