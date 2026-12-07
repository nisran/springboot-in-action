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

### Specification（动态查询）· 2026-12-07

- **载体**：UserEntity（同块 A）——`enabled / usernameContains / pointsAtLeast` 三个谓词自由组合。
- **代码**：`UserRepository` 追加 `JpaSpecificationExecutor`（接口零实现代码，代理自动配齐 `findAll(spec)` 等方法）；`repository/UserSpecs` 静态工厂返回 `Specification<UserEntity>` lambda。
- **测试**：`UserSpecificationTest`——单条件、and 组合排除禁用用户、**括号实验**：造一个 points 达标但 `enabled=false` 的用户，`enabled().and(username or points)` 不含它，`enabled().and(username).or(points)` 含它——同一组谓词，括号挪一位成员集就变，正是笔记卖点 "where a and (b or c)" 的活演示。
- **要点**：
  - Specification = Criteria API 的函数式包装，适合"条件个数/组合运行时才定"的列表筛选；简单固定条件仍用方法名派生，别为派生查询套 Specification；
  - 已知短板（笔记口径：QueryDSL 更现代）：属性名是字符串（`root.get("username")` 拼错要到运行时才炸），无类型安全；
  - 动态拼法惯例：每个工厂方法各自返回谓词，调用方 `.and/.or` 组合，条件不传就少拼一段。

### Auditing 四注解（订单线）· 2026-12-07

- **载体**：OrderEntity——创建/修改留痕是订单的真实需求；`createdAt` 从手搓 `now()` 升级为 `@CreatedDate`（手搓→框架的真实改造故事）。
- **代码**：`OrderEntity` 加 `@EntityListeners(AuditingEntityListener.class)` + 四注解字段（`createdBy/lastModifiedAt/lastModifiedBy` 新列，createdAt 复用）；`config/JpaAuditingConfig` 开 `@EnableJpaAuditing(auditorAwareRef)`，`AuditorAware<String>` 占位落 `"system"`（boot-lab 无 spring-security-core，SecurityContext 取真人留第 09 章）。
- **测试**：`OrderAuditingTest`——insert 填满四件套；改状态后 lastModified* 更新、createdAt 原值不动（断言值取自重查，规避 H2 微秒截断）。老订单链路（OrderServiceTest/OrderPointsTest/ShopControllerTest）回归全绿。
- **要点 / 坑**：
  - `@LastModifiedDate` insert 时也会填（不是只有 update 才有值）；
  - 新增审计列**故意可空**：真库已有行时 `ALTER TABLE ADD COLUMN NOT NULL`（无默认值）直接失败，`ddl-auto: update` 加不出列；
  - 审计靠 `AuditingEntityListener`（@PrePersist/@PreUpdate 钩子）+ `AuditorAware` 供人——不开 `@EnableJpaAuditing` 四注解全是摆设。

### 实体七钩子 + 通用 changelog 账本（订单线）· 2026-12-07

- **载体**：OrderEntity 挂第二个监听 `OrderLifecycleListener`（Spring `@Component`，`@EntityListeners` 引用 Spring bean 可注入——实测生效）。
- **结构**：`@PostLoad` 快照（status/quantity/totalAmount → 实体 `@Transient` 字段）→ `@PreUpdate` diff 发 `ChangelogEvent` → `ChangelogListener` 落通用账本 `changelog`（`type`+`biz_id` 判别业务线，ORDER 先用，其他线加枚举值即可）；`changed_by` 复用 `AuditorAware`。其余五钩子各一行指纹日志（测试开 DEBUG 看）。
- **测试**：`OrderChangelogTest` 5 用例——改 1 字段 1 行 / 改 2 字段 2 行 / insert 不落行 / delete 不落行 / **回滚不留痕**（TransactionTemplate + setRollbackOnly 整体回滚后断言空）。
- **本块最大发现（坑）**：**AFTER_COMMIT 投递陷阱**——`@PreUpdate` 在提交期 flush 里触发，此时发的事件赶不上 `@TransactionalEventListener(AFTER_COMMIT)` 的投递快照，**静默丢弃**（首版 5 测试挂 2 就是它）。OrderPointsListener 不踩雷，因为它的事件在 Service 业务代码里发，不在 flush 当口。解法：changelog 改 `@EventListener` **同事务落账**——审计语义反而更优（账本与业务变更原子提交，回滚即不留痕）。
- **要点**：
  - `@Transient` 快照字段不入库、也不参与 merge 拷贝——merge 路径下新副本靠自己的 `@PostLoad` 重新快照，旧值一定正确；
  - `@PostUpdate` 里滚动快照，同事务二次修改的 diff 才对；
  - 同事务 persist 后再改的极端路径快照为 null，`@PreUpdate` 防御跳过；
  - orders 真实系统不物理删（@PreRemove 日志注明，演示用钩子）。



