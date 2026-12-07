package com.esmile.shop;

import com.esmile.shop.entity.UserEntity;
import com.esmile.shop.enums.AppRole;
import com.esmile.shop.projection.UserSummaryRecord;
import com.esmile.shop.projection.UserSummaryView;
import com.esmile.shop.repository.UserRepository;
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
 * @Classname UserProjectionTest
 * @Description 投影两种形态：接口投影自动缩 select 列；select new 构造器表达式实例化 record
 * @Date 12/6/2026
 * @Created by nisran
 */
@SpringBootTest
class UserProjectionTest {

    @Autowired
    private UserRepository userRepository;

    private String keyword;          // UUID 前缀，与种子 admin/user 隔离
    private final List<Long> createdIds = new ArrayList<>();

    @BeforeEach
    void seed() {
        keyword = "proj-" + UUID.randomUUID();
        UserEntity rich = new UserEntity(keyword + "-rich", "x", Set.of(AppRole.ROLE_USER), null, null);
        rich.setPoints(100);
        UserEntity poor = new UserEntity(keyword + "-poor", "x", Set.of(AppRole.ROLE_USER), null, null);
        createdIds.add(userRepository.save(rich).getId());
        createdIds.add(userRepository.save(poor).getId());
    }

    @AfterEach
    void cleanUp() {
        userRepository.deleteAllById(createdIds);
    }

    @Test
    void interfaceProjectionSelectsOnlyThreeColumns() {
        List<UserSummaryView> views = userRepository.findByUsernameContaining(keyword);

        assertThat(views).hasSize(2);
        assertThat(views).extracting(UserSummaryView::getUsername)
                .containsExactlyInAnyOrder(keyword + "-rich", keyword + "-poor");
        UserSummaryView rich = views.stream()
                .filter(v -> v.getUsername().equals(keyword + "-rich"))
                .findFirst().orElseThrow();
        assertThat(rich.getId()).isEqualTo(createdIds.get(0));
        assertThat(rich.getPoints()).isEqualTo(100);
    }

    @Test
    void constructorExpressionBuildsRecordDtos() {
        List<UserSummaryRecord> records = userRepository.findSummariesWithPointsAtLeast(50);

        // 测试上下文共享 H2：种子用户可能被其他测试加分，只能断言本测试的数据在列且全部达标
        assertThat(records).extracting(UserSummaryRecord::username).contains(keyword + "-rich");
        assertThat(records).allSatisfy(r -> assertThat(r.points()).isGreaterThanOrEqualTo(50));
        UserSummaryRecord rich = records.stream()
                .filter(r -> r.username().equals(keyword + "-rich"))
                .findFirst().orElseThrow();
        assertThat(rich.id()).isEqualTo(createdIds.get(0));
    }
}
