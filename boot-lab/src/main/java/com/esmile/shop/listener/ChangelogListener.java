package com.esmile.shop.listener;

import com.esmile.shop.entity.ChangelogEntity;
import com.esmile.shop.event.ChangelogEvent;
import com.esmile.shop.repository.ChangelogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.AuditorAware;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * @Description 变更事件落账本：同事务直接写——账本与业务变更原子提交，回滚即不留痕。
 * 不能用 @TransactionalEventListener(AFTER_COMMIT)：@PreUpdate 在提交期 flush 里发的事件赶不上 AFTER_COMMIT 的投递快照，会被静默丢弃
 * @Date 12/7/2026
 * @Created by nisran
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChangelogListener {

    private final ChangelogRepository changelogRepository;
    private final AuditorAware<String> auditorAware;

    @EventListener
    public void onChangelog(ChangelogEvent event) {
        String changedBy = auditorAware.getCurrentAuditor().orElse("system");
        List<ChangelogEntity> rows = event.changes().stream()
                .map(c -> new ChangelogEntity(event.type(), event.bizId(), c.field(), c.oldValue(), c.newValue()))
                .peek(row -> row.setChangedBy(changedBy))
                .toList();
        changelogRepository.saveAll(rows);
        log.info("changelog 落账 {} 行：type={} bizId={} by={}", rows.size(), event.type(), event.bizId(), changedBy);
    }
}
