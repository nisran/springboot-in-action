# JPA 实验记录 · 08-SpringData与JPA 实现线

> 归属：`boot-lab/docs` · 类型：实验记录 · 创建：2026-12-06
> 上游笔记：[08-SpringData与JPA.html](../../../docs/interview/04-spring/08-SpringData与JPA.html) §02
> 流程：一块 = 代码 + 测试 + 本文记录，一个独立 commit；块清单只记已完成的。

---

## 已完成块

### Projection（接口投影 + 构造器表达式）· 2026-12-06

- **载体**：UserEntity——列表页只要 id/username/points，不查 password/idCard/roles（真实卖点：省列 + 不把敏感列带出 DAO 层）。
- **代码**：`shop/projection/UserSummaryView`（接口投影，getter 名对齐实体属性，自动缩 select 列）、`shop/projection/UserSummaryRecord`（record，配 `@Query select new` 构造器表达式）；`UserRepository.findByUsernameContaining / findSummariesWithPointsAtLeast`。
- **测试**：`UserProjectionTest`——UUID 前缀造数隔离种子；接口投影断言字段值；构造器表达式断言积分达标名单（上下文共享 H2，种子用户可能被其他测试加分，只断言自己造的数在列）。
- **要点**：
  - 接口投影（closed）由 Spring Data 按 getter 名生成 `select u.id, u.username, u.points`，类型层面就拿不到 password——省带宽 + 敏感列不出仓库层；
  - 构造器表达式 `select new 全限定名(...)` 是 @Query 路线的 DTO 投影，record 构造器直接可用（Boot 4.1 / Hibernate 7 验证通过）；
  - 两种形态对应笔记口径"接口投影 / DTO 构造表达式"。
