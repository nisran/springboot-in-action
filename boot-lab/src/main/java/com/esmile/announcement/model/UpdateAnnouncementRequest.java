package com.esmile.announcement.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * @Description 更新公告请求体：PUT 全量替换，三字段必填
 * @Date 12/18/2026
 * @Created by nisran
 */
public record UpdateAnnouncementRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank String content,
        @NotNull Boolean enabled) {
}
