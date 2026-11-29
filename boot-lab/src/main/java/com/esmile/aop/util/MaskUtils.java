package com.esmile.aop.util;

import com.esmile.aop.annotation.Mask;
import com.esmile.aop.annotation.MaskType;

import java.lang.reflect.Field;

/**
 * @Description 按 @Mask 注解就地掩码对象字段（反射遍历，值为 String 才处理）
 * @Date 11/28/2026
 * @Created by nisran
 */
public final class MaskUtils {

    private MaskUtils() {
    }

    public static void mask(Object target) {
        for (Field field : target.getClass().getDeclaredFields()) {
            Mask mask = field.getAnnotation(Mask.class);
            if (mask == null) {
                continue;
            }
            field.setAccessible(true);
            try {
                if (field.get(target) instanceof String value && !value.isBlank()) {
                    field.set(target, maskByType(value, mask.value()));
                }
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("脱敏反射失败: " + field.getName(), e);
            }
        }
    }

    private static String maskByType(String value, MaskType type) {
        return switch (type) {
            case PHONE -> value.length() == 11
                    ? value.substring(0, 3) + "****" + value.substring(7)
                    : "***";
            case ID_CARD -> value.length() == 18
                    ? value.substring(0, 6) + "********" + value.substring(14)
                    : "***";
        };
    }
}
