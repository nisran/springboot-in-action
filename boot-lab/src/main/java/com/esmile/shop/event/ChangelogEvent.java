package com.esmile.shop.event;

import com.esmile.shop.enums.ChangelogType;

import java.util.List;

/**
 * @Description 字段级变更事件：@PreUpdate diff 产出，AFTER_COMMIT 由 ChangelogListener 落账本
 * @Date 12/7/2026
 * @Created by nisran
 */
public record ChangelogEvent(ChangelogType type, Long bizId, List<FieldChange> changes) {

    /** 单字段新旧值 */
    public record FieldChange(String field, String oldValue, String newValue) {
    }
}
