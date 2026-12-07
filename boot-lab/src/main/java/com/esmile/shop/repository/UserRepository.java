package com.esmile.shop.repository;

import com.esmile.shop.entity.UserEntity;
import com.esmile.shop.projection.UserSummaryRecord;
import com.esmile.shop.projection.UserSummaryView;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * @Description 用户仓库，方法名派生查询（拼错字段启动即报错，fail-fast）
 * @Date 11/28/2026
 * @Created by nisran
 */
public interface UserRepository extends JpaRepository<UserEntity, Long>,
        JpaSpecificationExecutor<UserEntity> {

    Optional<UserEntity> findByUsername(String username);

    boolean existsByUsername(String username);   // 种子幂等判断用

    /** 原子累加积分：避免并发下单丢更新（不加 clearAutomatically，防止清掉同事务库存脏检查） */
    @Modifying
    @Query("update UserEntity u set u.points = u.points + :points where u.id = :userId")
    int incrementPoints(@Param("userId") Long userId, @Param("points") int points);

    /** 接口投影：SQL 只 select 三列，列表页不查 password/idCard/roles */
    List<UserSummaryView> findByUsernameContaining(String keyword);

    /** 构造器表达式：select new 实例化 DTO，投影的第二种形态 */
    @Query("select new com.esmile.shop.projection.UserSummaryRecord(u.id, u.username, u.points) " +
            "from UserEntity u where u.points >= :minPoints")
    List<UserSummaryRecord> findSummariesWithPointsAtLeast(@Param("minPoints") int minPoints);
}
