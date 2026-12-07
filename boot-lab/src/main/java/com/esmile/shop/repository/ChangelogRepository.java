package com.esmile.shop.repository;

import com.esmile.shop.entity.ChangelogEntity;
import com.esmile.shop.enums.ChangelogType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * @Description 变更账本仓库，只追加不修改
 * @Date 12/7/2026
 * @Created by nisran
 */
public interface ChangelogRepository extends JpaRepository<ChangelogEntity, Long> {

    List<ChangelogEntity> findByTypeAndBizId(ChangelogType type, Long bizId);
}
