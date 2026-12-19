# 站点公告（announcement）

> 归属：`boot-lab/docs` · 类型：专题 How · 维护起点：2026-12-18
> **本文职责**：公告域的模型、API 契约、鉴权与种子。公告是 Cache-Aside 的教学载体——缓存编排与约束一律在 [redis.md](redis.md)，本文不重复。

## 1. 定位与模型

读多写少的独立小域：客户端高频拉公告详情，管理端低频改内容。一张 `announcements` 表（真源 = JPA 实体，`ddl-auto=update` 自动建表）：

| 字段 | 说明 |
|---|---|
| id | IDENTITY 自增 |
| title | 唯一——只为种子幂等判断（同 products.name），非业务约束 |
| content | text |
| enabled | 上下架标记；本轮 GET **不**按它过滤——过滤会让缓存命中与 404 语义搅在一起，留给后续块 |
| createdAt / updatedAt | JPA auditing（同 OrderEntity 口径，业务表时间用 `LocalDateTime`） |

## 2. API 契约

| 接口 | 鉴权 | 说明 |
|---|---|---|
| `GET /api/announcements/{id}` | 登录 | 读路径：Cache-Aside miss 回源回填（[redis.md §6](redis.md#6-cache-aside-编排落地站点公告-2026-12-18)） |
| `GET /api/announcements/{id}/breakdown` | 登录 | 教学演示：击穿互斥锁重建读路径（redis.md §10），业务读请走上面普通 GET |
| `PUT /api/announcements/{id}` | `@PreAuthorize("hasRole('ADMIN')")`，否则 403 | 全量替换 title/content/enabled；写路径：**先更新 DB 再删缓存**（V2 延迟双删可选策略 → [redis.md §7](redis.md)） |

错误体统一 `{code,message}`：

- 404 `ANNOUNCEMENT_NOT_FOUND`（GET 与 PUT 皆可）；
- 400 = `@Valid` 违规（title/content 非空且 title ≤200、enabled 必填）。

**本轮未做**（2026-12-18 拍板最小面）：POST 创建（201）、公开列表、GET permitAll 公开化——要加时同步本文 + bruno。

## 3. 种子与 bruno

- 种子 2 条（`DataInitializer`，`existsByTitle` 幂等，重启不重复插）。
- `bruno/announcement/` **按文件夹跑**：1 详情（连跑两次看 MISS→HIT）→ 2 更新（EVICT）→ 3 再查（重建）→ 4 击穿互斥锁（DEL 后并发打，看单人回源）。跑前先 `auth/1-登录`（admin/123456；PUT 要 ADMIN，user token 403）。
- 现场三件套：`redis-cli GET announcement:1`（JSON 原文）、`redis-cli TTL announcement:1`（剩余秒数）、控制台 `MISS/HIT/EVICT` 日志行。

## 改动同步提醒

- 表 / 接口 / 鉴权变化 → 本文 + [data-model.md](data-model.md)（表结构与分域）；
- 缓存编排变化 → [redis.md](redis.md)。
