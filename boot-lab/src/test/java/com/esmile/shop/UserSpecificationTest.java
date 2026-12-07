package com.esmile.shop;

import com.esmile.shop.entity.UserEntity;
import com.esmile.shop.enums.AppRole;
import com.esmile.shop.repository.UserRepository;
import com.esmile.shop.repository.UserSpecs;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @Classname UserSpecificationTest
 * @Description Specification 动态查询：单条件 / and 组合 / 括号位置决定语义（a and (b or c) vs (a and b) or c）
 * @Date 12/7/2026
 * @Created by nisran
 */
@SpringBootTest
class UserSpecificationTest {

    @Autowired
    private UserRepository userRepository;

    private String keyword;          // UUID 前缀，与种子 admin/user 隔离
    private final List<Long> createdIds = new ArrayList<>();

    @BeforeEach
    void seed() {
        keyword = "spec-" + UUID.randomUUID();
        UserEntity rich = new UserEntity(keyword + "-rich", "x", Set.of(AppRole.ROLE_USER), null, null);
        rich.setPoints(100);
        UserEntity poor = new UserEntity(keyword + "-poor", "x", Set.of(AppRole.ROLE_USER), null, null);
        UserEntity vip = new UserEntity(keyword + "-vip", "x", Set.of(AppRole.ROLE_USER), null, null);
        vip.setPoints(500);
        vip.setEnabled(false);       // points 达标但被禁用——括号实验的关键角色
        createdIds.add(userRepository.save(rich).getId());
        createdIds.add(userRepository.save(poor).getId());
        createdIds.add(userRepository.save(vip).getId());
    }

    @AfterEach
    void cleanUp() {
        userRepository.deleteAllById(createdIds);
    }

    @Test
    void singleConditionMatchesByKeyword() {
        List<UserEntity> users = userRepository.findAll(UserSpecs.usernameContains(keyword));

        assertThat(users).extracting(UserEntity::getUsername)
                .containsExactlyInAnyOrder(keyword + "-rich", keyword + "-poor", keyword + "-vip");
    }

    @Test
    void andCompositionExcludesDisabled() {
        List<UserEntity> users = userRepository.findAll(
                UserSpecs.enabled().and(UserSpecs.usernameContains(keyword)));

        assertThat(users).extracting(UserEntity::getUsername)
                .containsExactlyInAnyOrder(keyword + "-rich", keyword + "-poor");
    }

    @Test
    void parenthesisPlacementChangesMembership() {
        // a and (b or c)：vip 被 enabled 挡掉，or 分支白搭
        List<UserEntity> grouped = userRepository.findAll(
                UserSpecs.enabled().and(
                        UserSpecs.usernameContains(keyword).or(UserSpecs.pointsAtLeast(500))));
        assertThat(grouped).extracting(UserEntity::getUsername)
                .contains(keyword + "-rich", keyword + "-poor")
                .doesNotContain(keyword + "-vip");

        // (a and b) or c：vip 从 points 分支进来——同一组谓词，括号挪一位结果就变
        List<UserEntity> flattened = userRepository.findAll(
                UserSpecs.enabled().and(UserSpecs.usernameContains(keyword))
                        .or(UserSpecs.pointsAtLeast(500)));
        assertThat(flattened).extracting(UserEntity::getUsername)
                .contains(keyword + "-rich", keyword + "-poor", keyword + "-vip");
    }
}
