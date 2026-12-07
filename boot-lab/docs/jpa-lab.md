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

### 持久化上下文四指纹（§04 实验组）· 2026-12-07

- **零生产代码**：只加 `PersistenceContextTest`（4 用例），复用 OrderEntity；`generate_statistics=true` 只在测试配置开，SQL 计数用 Hibernate `Statistics`。
- **四指纹**（各自证明一个面试考点）：
  1. 同事务两次 `findById`：`prepareStatementCount=1` + `assertSame` 同一对象——一级缓存 = Identity Map；
  2. 脏检查：查出来**不调 save** 只改字段，`entityUpdateCount=1`，提交后库里已是新值——"你没写 update，SQL 却发了"；
  3. 查询前自动 flush：改完直接用 EntityManager 发 JPQL，`entityUpdateCount=1`（flush 刷的）+ `queryExecutionCount=1`，查询结果已含新值——flush mode AUTO；
  4. detach：`em.contains=false` 后改字段，`entityUpdateCount=0`、库里不变——事务边界 = 持久化上下文生命周期。
- **计数器选择教训**：裸 `prepareStatementCount` 被块 D 的 changelog 同事务 insert 污染（dirtyCheck 窗口 prepare=3 = select + update + **insert changelog**）——语义计数器（`entityUpdateCount` / `queryExecutionCount`）才是稳指纹。反向价值：这正好是块 D"同事务落账"活的跨块实锤。
- **呼应**：块 C/D 测试里"reload 后 save"走的是 merge 路径（detached → 管理副本）；本组走 managed 路径（同事务查出即改，提交自动 update）——两条路径都到齐了。
- **一级缓存扩展组（同文件 +4 用例）**：
  5. `em.clear()` 后再 findById：`prepare=2`、`em.contains(first)=false`、两对象不同——缓存可主动清空，清空即全部脱管；
  6. 跨事务两次 findById（repo 隐式事务）：`prepare=2`、对象不同——一级缓存跟事务走，**不是全局缓存**；
  7. `em.persist` 后 `em.find`：`prepare=1`（只有 insert，IDENTITY 立即执行）、`isSameAs`——insert 也进缓存，find 不发 select；
  8. 同一 JPQL 发两遍：`queryExecutionCount=2`（查询必打库，不走一级缓存）但 `isSameAs`——Identity Map 把两行装配成同一对象。
  与 1 合起来一句话：**一级缓存 = 事务内按主键去重**——findById/em.find 查它，JPQL 不查但结果进它，clear 清它，事务关它亡。

### @Version 乐观锁（§06，挂库存行）· 2026-12-07

- **真实发现**：`OrderServiceImpl` 扣库存 = 查出来 `setStock` + 脏检查自动 update（查改路径），并发两笔后提交**静默覆盖**前笔扣减（丢更新，库存少扣）。本块给 `ProductEntity` 加 `@Version`（`@ColumnDefault("0")`，真库 ALTER 加列对旧行成立）。
- **测试**：`OptimisticLockTest` 5 用例——
  1. 双副本并发扣减，第二笔 save 抛 `ObjectOptimisticLockingFailureException`（repository 代理做的异常翻译；EM 直出 jakarta `OptimisticLockException`）；
  2. 失败方 reload 最新版本再改成功——库存两笔都落地（10→8，无版本丢更新会变 9），version=2；
  3. 更新成功 version 0→1 自增；
  4. **批量 JPQL update 绕过版本**（笔记注意点实锤）：`update set stock=stock-1` 生效但 version 不动；
  5. 悲观锁对位：`em.find(id, PESSIMISTIC_WRITE)` 生成 `select ... for update`（SQL DEBUG + OutputCapture 抓指纹），锁随事务释放。
- **行为变化**：并发下单第二单从"静默覆盖"变"抛异常"——Controller 层转 400/重试不在本块（仅 Repository+测试 scope），shop.md 决策行已声明。
- **要点**：merge 路径下 @Version 随 detached 状态一起拷贝，旧版本 flush 比对命中 0 行即异常；乐观锁适合冲突少的更新，热点行（秒杀库存）该用悲观锁——两者在本块都有指纹。






