package com.esmile.shop.listener;

import com.esmile.shop.entity.OrderEntity;
import com.esmile.shop.enums.ChangelogType;
import com.esmile.shop.event.ChangelogEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.PostRemove;
import jakarta.persistence.PostUpdate;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreRemove;
import jakarta.persistence.PreUpdate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * @Description 订单七钩子监听（Spring bean，可注入）：@PostLoad 快照 → @PreUpdate diff 发变更事件，其余钩子指纹日志
 * @Date 12/7/2026
 * @Created by nisran
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderLifecycleListener {

    private final ApplicationEventPublisher eventPublisher;

    @PostLoad
    public void postLoad(OrderEntity order) {
        order.setSnapshot(snapshot(order));
        log.debug("[钩子] @PostLoad orderId={} 快照={}", order.getId(), order.getSnapshot());
    }

    @PrePersist
    public void prePersist(OrderEntity order) {
        log.debug("[钩子] @PrePersist 即将 insert，status={}", order.getStatus());
    }

    @PostPersist
    public void postPersist(OrderEntity order) {
        log.debug("[钩子] @PostPersist insert 完成 orderId={}", order.getId());
    }

    @PreUpdate
    public void preUpdate(OrderEntity order) {
        Map<String, String> before = order.getSnapshot();
        if (before == null) {                       // 同事务先 persist 再改的极端路径：没有旧值可 diff
            return;
        }
        Map<String, String> after = snapshot(order);
        List<ChangelogEvent.FieldChange> changes = new ArrayList<>();
        after.forEach((field, newValue) -> {
            String oldValue = before.get(field);
            if (!newValue.equals(oldValue)) {
                changes.add(new ChangelogEvent.FieldChange(field, oldValue, newValue));
            }
        });
        if (changes.isEmpty()) {
            return;
        }
        log.debug("[钩子] @PreUpdate 检出变更 {}", changes);
        eventPublisher.publishEvent(new ChangelogEvent(ChangelogType.ORDER, order.getId(), changes));
    }

    @PostUpdate
    public void postUpdate(OrderEntity order) {
        log.debug("[钩子] @PostUpdate update 完成 orderId={}", order.getId());
        order.setSnapshot(snapshot(order));         // 快照滚动到最新，同事务二次修改 diff 才正确
    }

    @PreRemove
    public void preRemove(OrderEntity order) {
        log.debug("[钩子] @PreRemove 即将 delete orderId={}（真实系统订单不物理删，用状态删/软删）", order.getId());
    }

    @PostRemove
    public void postRemove(OrderEntity order) {
        log.debug("[钩子] @PostRemove delete 完成 orderId={}", order.getId());
    }

    /** 关心变更的业务字段快照（LinkedHashMap 保 diff 顺序稳定） */
    private Map<String, String> snapshot(OrderEntity order) {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("status", String.valueOf(order.getStatus()));
        map.put("quantity", String.valueOf(order.getQuantity()));
        map.put("totalAmount", String.valueOf(order.getTotalAmount()));
        return map;
    }
}
