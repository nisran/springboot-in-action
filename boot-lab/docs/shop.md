# Shop 专题：电商下单链路业务骨架

> 归属：`boot-lab/docs` · 类型：实现规格 · 更新：2026-11-30
> 上游：[文档地图](README.md) · 切面规格：[aop.md](aop.md) · 用户表基线：[jpa.md](jpa.md)
> **本文职责**：模拟业务底盘 —— products/orders 模型、下单主链路、对外 API 契约、种子数据、实现约束。
> 为什么要有它：AOP 场景、事务、缓存、JWT 后续全部长在同一条业务线上（AOP 场景的"载体"决策记录见 PRD）。

---

## 1. 业务模型

### 1.1 表结构（`ddl-auto: update` 自动生成，users 表基线在 [jpa.md §1.1](jpa.md#11-表结构ddl-auto-update-自动生成)）

```sql
products
├── id          BIGSERIAL PK
├── name        VARCHAR(255) UNIQUE NOT NULL
├── price       NUMERIC(10,2) NOT NULL
├── stock       INT NOT NULL
└── version     BIGINT NOT NULL DEFAULT 0   -- @Version 乐观锁（§06，并发扣库存丢更新兜底）

orders                          -- 快照列模式：不建实体关联
├── id            BIGSERIAL PK
├── user_id       BIGINT NOT NULL
├── product_id    BIGINT NOT NULL
├── product_name  VARCHAR(255) NOT NULL   -- 下单瞬间的商品名快照
├── quantity      INT NOT NULL
├── total_amount  NUMERIC(12,2) NOT NULL
├── status        VARCHAR(20) NOT NULL    -- OrderStatus 枚举名字符串
├── created_at    TIMESTAMP NOT NULL      -- @CreatedDate（auditing 接管，原手搓 now()）
├── created_by    VARCHAR(64)             -- @CreatedBy，无认证体系暂落 "system"
├── last_modified_at  TIMESTAMP           -- @LastModifiedDate（列可空：真库对旧行 ALTER ADD NOT NULL 会失败）
└── last_modified_by  VARCHAR(64)         -- @LastModifiedBy

point_records                   -- 积分流水（账本：一单一条）
├── id            BIGSERIAL PK
├── user_id       BIGINT NOT NULL
├── order_id      BIGINT NOT NULL UNIQUE  -- 幂等键：一单只加一次
├── points        INT NOT NULL            -- 1 元 = 1 分（向下取整）
└── created_at    TIMESTAMP NOT NULL

changelog                       -- 通用字段级变更账本（只追加；idx: type+biz_id）
├── id          BIGSERIAL PK
├── type        VARCHAR(32) NOT NULL    -- ChangelogType：ORDER（其他业务线接入加值）
├── biz_id      BIGINT NOT NULL         -- 业务主键，不建实体关联
├── field       VARCHAR(64) NOT NULL    -- 变更字段名
├── old_value   VARCHAR(255)            -- 旧值字符串化
├── new_value   VARCHAR(255)
├── changed_by  VARCHAR(64)             -- AuditorAware 同源，暂落 "system"
└── changed_at  TIMESTAMP NOT NULL
```

### 1.2 关键设计决策

| 决策 | 理由 |
|---|---|
| orders 不用 `@ManyToOne`，存快照列 | 电商订单要的是"下单那一刻"的不可变快照；顺带免疫 `open-in-view: false` 后的 LAZY 坑（jpa.md §5.2） |
| 价格/金额用 `NUMERIC` + `BigDecimal` | 浮点算钱是经典事故 |
| OrderStatus `@Enumerated(STRING)` | jpa.md MUST 2：ORDINAL 是定时炸弹 |
| orders 挂 Auditing 四注解（`@EntityListeners(AuditingEntityListener)`） | 创建/修改留痕是订单的真实需求；`createdAt` 从手搓 `now()` 升级为 `@CreatedDate`（08 笔记 §03），填值入口 `JpaAuditingConfig`，无认证体系暂落 `"system"` |
| changelog 通用账本（`type`+`biz_id` 判别，不建实体关联） | 字段级变更审计是各业务线公共需求，一张表判别复用；订单的 `@PreUpdate` diff 产生，**同事务落账**（与业务变更原子提交，回滚即不留痕） |
| products 挂 `@Version` 乐观锁 | 扣库存是"查出来改"（OrderServiceImpl 脏检查路径），并发后提交会**静默覆盖**前笔扣减（丢更新）；加版本后后者抛乐观锁异常，业务层转重试/提示。注意：批量 JPQL update **不触发**版本比对，需手动带 where version |
| users 不建注册端点 | 注册=密码流，属 JWT M1（PRD）范畴；本轮用户来自种子数据，同时为脱敏切面备好 phone/id_card 素材 |
| 积分 = 流水账本 + 余额列 | `point_records.order_id` 唯一键做幂等；`users.points` 冗余余额便于详情页直读；发放走事务提交后异步（`AFTER_COMMIT`） |

## 2. 下单主链路（OrderServiceImpl.placeOrder）

Service 一律接口先行（`service` 包）+ 实现落 `service.impl`（2026-11-29 用户立规）：

```java
// com.esmile.shop.service.impl.OrderServiceImpl
@Loggable          // 02-AOP 场景②：日志切面（aop.md）
@Transactional(rollbackFor = Exception.class)   // 03 事务章：回滚规则；积分提交后异步发放
public OrderVO placeOrder(Long userId, Long productId, int quantity)
```

流程：查用户 → 查商品 → 校验库存（不足抛 `OUT_OF_STOCK`，事务回滚库存原样）→ 扣库存 → 落订单（含商品名快照 + 总额）→ 发布 `OrderPlacedEvent`（事务内）→ 事务提交 → `OrderPointsListener` 异步发积分（1 元 = 1 分，流水 + 余额）；回滚则不触发。

## 3. API 契约（RESTful，2026-11-29 起为全仓库铁律）

| 方法 | 路径 | 入参 | 成功 | 失败 |
|---|---|---|---|---|
| GET | `/api/users/{id}` | 路径 id | 200 `UserVO`（phone/idCard 已掩码，含 `points` 积分余额） | 404 `USER_NOT_FOUND` |
| GET | `/api/products` | — | 200 `List<ProductEntity>` | — |
| GET | `/api/products/{id}` | 路径 id | 200 `ProductEntity` | 404 `PRODUCT_NOT_FOUND` |
| POST | `/api/orders` | `{userId, productId, quantity}`（`@Valid`，quantity≥1） | **201** `OrderVO` | 404 `USER_NOT_FOUND`/`PRODUCT_NOT_FOUND`；400 `OUT_OF_STOCK` / `VALIDATION_FAILED` |
| POST | `/api/products/{id}/seckill?delayMs=0` | 路径 id + `delayMs`（0~5000，教学旋钮） | 200 `SeckillVO`（剩余库存） | 404 `PRODUCT_NOT_FOUND`；400 `OUT_OF_STOCK`/`INVALID_REQUEST`；409 `LOCK_BUSY` |

> 秒杀端点 = redis.md §9 分布式锁教学演示场（锁保护扣库存临界区）；生产秒杀走 §8 闸门链路，不靠锁。

所有响应带 `X-Request-Id`；错误体维持 `{code,message}`，不重复放 requestId（2026-12-01 定）。

### 3.1 RESTful 约定（以后新接口一律遵守）

1. 资源名词用**复数**，URL 前缀 `/api/**`（对齐 PRD 的 `/api/auth/**`）；每个资源一个 Controller（UserController/ProductController/OrderController）；
2. 语义看 HTTP 方法：GET 查 / POST 建资源返 **201** / PUT 改 / DELETE 删——URL 里不出现动词；
3. 状态码分层：资源不存在 **404**；参数校验失败、业务规则违规（OUT_OF_STOCK 等）**400** 带 `{code,message}`；BizException 自带 HttpStatus（`BizException(code, message, status)`）；错误体统一由 `com.esmile.web.advice.GlobalExceptionHandler` 产出（校验 400 `VALIDATION_FAILED`、框架 4xx 保留原状态码且 code=`INVALID_REQUEST`、未处理异常 500 `INTERNAL_ERROR`）；
4. Service 一律**接口 + 实现**：`service` 包放接口、`service.impl` 放 `*Impl`（`@Service` 打在实现上）；
5. 枚举一律独立 `enums` 包（AppRole/OrderStatus），不与 entity 混放——entity 包只放表映射。

## 4. 种子数据（幂等）

`DataInitializer`（CommandLineRunner，exists 判断防重启撞 unique）：

- 用户：`admin`(id=1, ROLE_ADMIN, 13800000001, 110101199001011234)、`user`(id=2, ROLE_USER, 13900000002, 110101199202022345)、`disabled`(id=3, ROLE_USER, enabled=false, 13700000003, 110101199303033456)，密码均 123456（BCrypt）
- 商品：`iPhone 17 Pro`(id=1, 8999.00, 库存 100)、`机械键盘 K870`(id=2, 399.00, 库存 200)

## 5. 配置

PG 连接 / ddl-auto / OSIV：见 [jpa.md §5](jpa.md#5-配置详解)，本模块 `application.yml` 已按其落盘。

## 6. 实现约束（MUST）

1. 新接口一律遵守 §3.1 RESTful 约定（复数资源名 / 一资源一 Controller / 201·404·400 分层）；
2. Service 必须接口 + `service.impl` 实现；枚举进 `enums` 包，entity 包只放表映射；
3. 订单实体禁加 LAZY 实体关联——快照列模式是既定决策；要关联先改本文档；
4. 金额一律 `BigDecimal` + `NUMERIC`，禁 double；
5. 新枚举一律 `@Enumerated(STRING)`（继承 jpa.md MUST 2）；
6. 种子必须幂等（exists 判断，jpa.md MUST 8）；
7. 业务异常走 `BizException(ErrorCode, message, status)`；错误码统一在 `enums/ErrorCode` 定义，禁止散落裸字符串；错误响应统一由 `com.esmile.web.advice.GlobalExceptionHandler` 产出（`@RestControllerAdvice` 限定 shop 控制器，避免吞掉静态资源 404；只接 `Exception` 不接 `Error`，OOM 交给容器）；Controller 内禁止再写局部 `@ExceptionHandler`；
8. users 表结构改动 → 同步 [jpa.md](jpa.md)（路由表）；
9. 积分规则：1 元 = 1 分（`totalAmount` 向下取整）；`point_records.order_id` 唯一键是幂等底线，禁止去掉；
10. 积分余额用原子 `UPDATE users SET points = points + ?`，禁止"读出来再 set"；
11. 积分发放必须 `@TransactionalEventListener(AFTER_COMMIT)` + `@Async("pointsExecutor")`（启动类 `@EnableAsync`，专用池见 `shop/config/PointsAsyncConfig`：core 2/max 4/队列 200/CallerRuns，已包 DelegatingSecurityContext → 积分审计归属下单用户，身份仅审计）；回滚不触发，异步失败不回滚订单（记日志/补偿），禁止改回事务内同步发分。

## 7. 改动同步提醒

- 实体/下单流程/API 契约变化 → 本文 + PRD（API 契约如与认证相关）
- 秒杀端点/分布式锁编排变化 → 本文 §3 + [redis.md](redis.md) §9
- 下单链路上的切面变化 → [aop.md](aop.md)
- 积分规则/表结构变化 → 本文 §1/§2 + [jpa.md](jpa.md)（users.points）
- 积分触发时机/异步配置变化 → 本文 §2/§6
