package com.esmile.shop.repository;

import com.esmile.shop.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * @Description 用户仓库，方法名派生查询（拼错字段启动即报错，fail-fast）
 * @Date 11/28/2026
 * @Created by nisran
 */
public interface UserRepository extends JpaRepository<UserEntity, Long> {

    Optional<UserEntity> findByUsername(String username);

    boolean existsByUsername(String username);   // 种子幂等判断用
}
