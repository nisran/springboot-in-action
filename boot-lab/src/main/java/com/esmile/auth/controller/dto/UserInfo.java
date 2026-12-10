package com.esmile.auth.controller.dto;

import java.util.List;

/** 当前用户信息（PRD §8.3）。 */
public record UserInfo(
        String userId,
        String username,
        List<String> roles) {
}
