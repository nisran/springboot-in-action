package com.esmile.shop.model;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * @Description 下单请求体（record + Bean Validation，复用 validation 包演示过的注解体系）
 * @Date 11/28/2026
 * @Created by nisran
 */
public record OrderRequest(@NotNull Long userId,
                           @NotNull Long productId,
                           @Min(1) int quantity) {
}
