package com.esmile.shop.repository;

import com.esmile.shop.entity.UserEntity;
import org.springframework.data.jpa.domain.Specification;

/**
 * @Description 用户动态查询规格工厂：Criteria 谓词可 and/or 自由组合，括号位置决定语义
 * @Date 12/7/2026
 * @Created by nisran
 */
public final class UserSpecs {

    private UserSpecs() {
    }

    /** enabled = true */
    public static Specification<UserEntity> enabled() {
        return (root, query, cb) -> cb.isTrue(root.<Boolean>get("enabled"));
    }

    /** username like %keyword% */
    public static Specification<UserEntity> usernameContains(String keyword) {
        return (root, query, cb) -> cb.like(root.<String>get("username"), "%" + keyword + "%");
    }

    /** points >= minPoints */
    public static Specification<UserEntity> pointsAtLeast(int minPoints) {
        return (root, query, cb) -> cb.ge(root.<Integer>get("points"), minPoints);
    }
}
