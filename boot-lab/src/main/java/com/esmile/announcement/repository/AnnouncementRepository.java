package com.esmile.announcement.repository;

import com.esmile.announcement.entity.AnnouncementEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * @Description 公告仓库
 * @Date 12/18/2026
 * @Created by nisran
 */
public interface AnnouncementRepository extends JpaRepository<AnnouncementEntity, Long> {

    boolean existsByTitle(String title);   // 种子幂等判断用
}
