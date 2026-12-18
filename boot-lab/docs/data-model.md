# boot-lab 数据模型（ER 图）

> 归属：`boot-lab/docs` · 类型：全局速查 · 更新：2026-12-18
> **职责**：八张表的关系与关键字段，一眼看清。**真源是 JPA 实体**（`ddl-auto=update` 自动建表）；字段完整清单看实体类，字段语义归各专题（[jpa.md](jpa.md) / [shop.md](shop.md) / [jwt.md](jwt.md) / [announcement.md](announcement.md)）。

---

## 1. 全局关系图

图例：**实线 = 物理外键；虚线 = 逻辑关联（无 DB 约束，靠代码保证）**。

```mermaid
erDiagram
    users ||--o{ user_roles : "拥有角色(物理FK)"
    users ||..o{ orders : "下单(逻辑)"
    products ||..o{ orders : "被购买(逻辑)"
    orders ||..|| point_records : "一单一记录(逻辑)"

    users {
        bigint id PK
        varchar username "登录名(唯一)"
        varchar password "BCrypt 摘要"
        boolean enabled "false 拒绝登录"
        int points "积分余额(冗余)"
        timestamp tokens_valid_after "token 纪元(链撤销)"
        varchar phone "脱敏素材"
        varchar id_card "脱敏素材"
    }
    user_roles {
        bigint user_id FK
        varchar role "ROLE_USER / ROLE_ADMIN"
    }
    products {
        bigint id PK
        varchar name "商品名(唯一)"
        numeric price
        int stock "乐观锁扣减"
        bigint version "乐观锁版本"
    }
    orders {
        bigint id PK
        bigint user_id "逻辑关联 users"
        bigint product_id "逻辑关联 products"
        varchar product_name "下单时快照"
        int quantity
        numeric total_amount
        varchar status "CREATED/PAID/CANCELLED"
        timestamp created_at
        varchar created_by "审计"
        timestamp last_modified_at "审计"
    }
    point_records {
        bigint id PK
        bigint user_id "逻辑关联 users"
        bigint order_id "唯一: 一单一记录"
        int points
        timestamp created_at
    }
    changelog {
        bigint id PK
        varchar type "多态类型(ORDER)"
        bigint biz_id "关联业务 id"
        varchar field "变更字段"
        varchar old_value
        varchar new_value
        varchar changed_by
        timestamp changed_at
    }
    token_blacklist {
        varchar id PK "jti 与 kind 拼接"
        timestamp expires_at "token 自然过期时刻"
    }
    announcements {
        bigint id PK
        varchar title "标题(唯一:种子幂等)"
        text content
        boolean enabled "上下架标记"
        timestamp created_at "审计"
        timestamp updated_at "审计"
    }
```

> `changelog` 与 `token_blacklist` 不连任何表：前者是多态日志（`type + biz_id` 定位），后者按 token 而非用户定位。`announcements` 同样独立——Cache-Aside 教学载体（[redis.md](redis.md#6-cache-aside-编排落地站点公告-2026-12-18)）。

---

## 2. 分域速查

| 域 | 表 | 一句话 |
|---|---|---|
| 业务（shop） | `products` | 商品与库存，`version` 乐观锁防超卖 |
| | `orders` | 订单头，存 `product_name` 快照（商品改名不影响历史单） |
| | `point_records` | 积分账本，`order_id` 唯一保证一单只加一次（幂等） |
| | `changelog` | 字段级变更日志，多态表（`type + biz_id`），配套索引 `(type, biz_id)` |
| 用户（shop，认证复用） | `users` | 账号主体；`points` 是冗余余额，账本在 `point_records` |
| | `user_roles` | `@ElementCollection` 拆出的角色表，唯一约束 `(user_id, role)` |
| 安全（auth） | `token_blacklist` | jti 级黑名单：登出吊销 + 已用 RT 登记，共一张表 |
| 公告（announcement） | `announcements` | 公告主体，Cache-Aside 教学载体（[redis.md §6](redis.md)） |

---

## 3. 关键字段口径（易错、非显然的）

| 字段 | 口径 |
|---|---|
| `users.tokens_valid_after` | 链撤销截止时刻：该用户 `iat < 此值` 的 token 全部拒绝；NULL = 从未撤销。旧 Caffeine 版是 8 天 TTL，现为持久列 → [jwt.md §3.3](jwt.md#33-黑名单三类记录pg-落库) |
| `token_blacklist.id` | `jti + "#" + kind` 拼接：同一 RT 登出时要同时写 `REVOKED` 与 `USED_REFRESH` 两行，只用 jti 会主键冲突 |
| `token_blacklist.expires_at` | 读时惰性忽略（`expires_at > now` 才算有效），`@Scheduled` 每小时物理清理防膨胀 |
| `orders.product_name` | 下单时快照，不是 join 现查——商品改名/下架后历史单仍可读 |
| `orders.snapshot` | 实体里有但**不入库**（`@Transient`）：changelog 的 diff 中间态，勿找对应列 |
| `point_records.order_id` | 唯一约束 → 同一订单重复投递/重试不会重复加分 |
| `products.version` | `@Version` 乐观锁；扣库存冲突即重试，见乐观锁演示 |
| `announcements.title` | 唯一只为种子幂等判断（同 `products.name`），非业务约束；GET 不按 `enabled` 过滤（过滤语义留给后续块） |
| `users.password` | 只存 BCrypt 摘要，任何日志/响应不得出现 |
| `users.phone` / `users.id_card` | 脱敏切面素材，完整身份信息属敏感数据 |

---

## 4. 约定

1. **物理外键只有一条**：`user_roles.user_id → users.id`（`@ElementCollection` 自动生成）。`orders` / `point_records` 的 id 列都是逻辑关联——教学简化，靠代码保证一致性；生产按需补 FK。
2. **表名避开保留字**：`users` 加 s（PG 的 `user` 是保留字），实体上 `@Table(name = "users")` 显式声明。
3. **建表方式**：本期 `spring.jpa.hibernate.ddl-auto: update`（教学档位）；生产切换到 Flyway + `validate` → [jpa.md §5](jpa.md#5-配置详解)。
4. **时间类型混用**：`users.tokens_valid_after` 与 `token_blacklist.expires_at` 是 `Instant` → `timestamptz`；业务表时间用 `LocalDateTime` → `timestamp`（无时区）。
