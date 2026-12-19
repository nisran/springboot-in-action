# Redis 接入与缓存层

> 归属：`boot-lab/docs` · 类型：专题 How · 维护起点：2026-12-18
> **本文职责**：Redis 接入（客户端、连接、验证）与缓存层编排（Cache-Aside）的 How 与实现约束。
> Redis 线没有独立 PRD——决策记录（为什么这么做）也记在本文。

## 1. 客户端选型（决策记录）

| 项 | 决定 | 理由 |
|---|---|---|
| 客户端 | **Lettuce**（starter 自带，Boot 默认） | Netty 底座、连接共享线程安全、同步/异步一体；Jedis 同步简单、Redisson 偏分布式锁与成套工具——教学线只要连接与数据结构，选默认即可 |
| starter | `spring-boot-starter-data-redis` | Boot 4.1.3 BOM 仍叫原名（不像 web→webmvc 那批改名），已在本地 BOM 核实 |

不引 Jedis / Redisson：无对应需求（无连接池调优、无分布式锁），多一个客户端就多一份序列化与配置分叉。

## 2. 连接配置

`application.yml` → `spring.data.redis`（Boot 3+ 前缀；老的 `spring.redis` 已不存在）：

| 配置 | 值 | 说明 |
|---|---|---|
| `spring.data.redis.host` | `${REDIS_HOST:localhost}` | 与 PG 同款环境变量覆盖风格 |
| `spring.data.redis.port` | `${REDIS_PORT:6379}` | |

本机基线：brew `redis 8.6.2` 常驻服务，`redis-cli ping` → `PONG`。
连接池：Lettuce 单连接共享即可支撑教学量级，不配池。
已知无害告警：启动/测试日志出现 `Can not find io.netty.resolver.dns.macos...`（Netty 缺原生 DNS 解析器，回退系统默认；本地 localhost 直连不走 DNS，不补依赖消音）。

## 3. 验证方式（怎么知道接上了）

starter 自动装配 `RedisHealthIndicator`，本块**零业务代码**，验证走健康检查：

```
GET /actuator/health → components.redis.status = "UP"
```

bruno：`actuator/1-health` 已断言 redis 组件 UP——Redis 没起或没接上，该请求会红。

## 4. 实现约束（MUST）

1. **测试不碰真实 Redis**：缓存组件必须可注入假实现（沿用 `CachedTokenBlacklist` 的构造注入模式），与 jpa.md §6「测试用 H2 替身」同一条纪律；
2. **缓存只是加速层，真相永远在 DB**——缓存清空 / 重启 / 整体失效不允许影响任何正确性；
3. key 命名 = `业务名:{id}`；value = JSON 字符串（StringRedisTemplate + Jackson），**禁 JDK 序列化**（二进制 redis-cli 不可读、类版本脆）；
4. Cache-Aside 写路径顺序固定：**先更新 DB，再删缓存**（写「更新」而非「删除」会被并发读的旧值回填盖掉——那是延迟双删要修的洞，本线不采用）。

## 5. 决策记录

- 2026-12-18 拍板：Cache-Aside 落在**站点公告**（`com.esmile.announcement`，新造业务不挂 shop 商品）；实现用**手写 StringRedisTemplate 编排**，不用 `@Cacheable` 声明式——先把 get→miss 回源→set、先更 DB 再 DEL 的每一步看清。公告域模型/接口/鉴权 → [announcement.md](announcement.md)。
- 明确不塞进第一个场景（每个都是后续独立块）：穿透 / 击穿 / 雪崩、延迟双删、binlog/Canal 同步、`@Cacheable` 声明式对比、分布式锁、JWT 黑名单迁 Redis。
- JWT 黑名单**不迁** Redis：jwt.md §3.3 Q3 决策不变；README.md §3 的「换 Redis（未来）」行只在真换实现类那天生效。

## 6. Cache-Aside 编排落地（站点公告，2026-12-18）

```text
读  GET /api/announcements/{id}
    cache.get(announcement:{id}) ──HIT──▶ 直接返回
        │ MISS
        ▼
    repo.findById ──命中──▶ cache.put(JSON, TTL) ──▶ 返回
        │ 未命中
        ▼ 404，不缓存（穿透是后续块）

写  PUT /api/announcements/{id}
    repo.save（自事务，返回即已提交）──▶ cache.evict ──▶ 返回
    （顺序 = 先更新 DB 再删缓存；下次读自动重建）
```

| 件 | 落点 |
|---|---|
| 编排 | `AnnouncementServiceImpl`：读 miss 回源回填 / 404 不缓存；写先 DB 后 DEL（InOrder 单测锁死顺序） |
| 原语 | `AnnouncementCache` 接口 → `RedisAnnouncementCache`：key=`announcement:{id}`，value=JSON，TTL=`app.announcement.cache-ttl`（默认 30m） |
| 日志 | `MISS` / `HIT` / `EVICT` 三行 INFO，带 requestId，跑 bruno 时控制台直接看缓存行为 |
| 序列化 | 注入 Spring 容器的 `ObjectMapper`（**Jackson 3 包名 = `tools.jackson`**，异常是 unchecked 的 `JacksonException`）；`redis-cli GET announcement:1` 直接可读 |
| 测试 | Mockito 单测（mock repo/cache 验编排顺序；mock StringRedisTemplate 验 key/TTL/JSON 往返），**不碰真实 Redis**（§4-1） |
| bruno | `bruno/announcement/` 三连：详情连跑看 MISS→HIT → 更新看 EVICT → 再查看重建 |

## 7. 延迟双删（V2 写策略，2026-12-18）

修的洞 = miss 回填竞态：读线程「DB 读到旧值 → put 回填」的缝里卡进写线程的 save+evict，回填发生在删除之后，旧值脏到 TTL。写路径抽成策略接口 `AnnouncementEvictStrategy`（只接管 save 之后的缓存动作；读路径与缓存原语 get/put/evict 两版完全一致——原语不动，策略换编排）：

| 策略 | 写路径动作 | 生效条件（`app.announcement.write-strategy`） |
|---|---|---|
| `ImmediateEvictStrategy`（默认） | evict 一次 = Cache-Aside 现状 | `aside`（缺省同） |
| `DelayedDoubleEvictStrategy` | evict → 调度 Δ 后第二次 evict | `double-delete`（调度器 bean 同条件装配，`ann-evict-` 线程） |

- Δ = `app.announcement.double-delete-delay`（默认 500ms）：经验值，覆盖一次回源耗时即可，非精确科学；
- **只减窗不消除**：第二删也可能丢（进程重启/调度丢失）——binlog/CDC（Change Data Capture，变更数据捕获）才是终态方案；
- 二次删幂等无害：删的是 key，回填永远来自 DB 当前值，最坏多一次 miss；
- 切换 = 改 yml 重启（同 aop 开关流）；控制台指纹：double-delete 下一条 PUT 两条 `EVICT`（间隔 Δ）；
- Framework 7 坑：`TaskScheduler.schedule(Runnable, Duration)` 重载已删，只能 `Instant`/`Trigger`。

## 8. 场景谱系：谁当家、怎么落库（2026-12-18 讨论记录）

**铁律**：事实源（SoT = Source of Truth）只能是 DB——判据 = 缓存全灭后从 DB 重建，系统依然正确。缓存的角色按职责轻重分三档：

| 错了的后果 | 策略 | 例子 |
|---|---|---|
| 资损/不可逆 | DB 定案，缓存只加速甚至不缓存 | 扣款、权限（黑名单走 PG 即此条） |
| 只是显示旧 | 缓存随便扛，TTL 兜底 | 公告、商品详情 |
| 瞬时超发但可对账回收 | 缓存做闸门 + DB 做事实 + 对账兜底 | 抢购、秒杀 |

**Write-Behind（异步写回）** = API 只写缓存立即返回、后台异步落 DB——「缓存临时当家，DB 最终记账」，合法性靠三条腿：必落库（重试/Outbox）、丢失可容忍或可重建、对账。缺任何一条就不是缓存而是主存（须按 AOF/副本/灾备工程化）。

| 落库路径 | 适合 | 丢失窗口 |
|---|---|---|
| ① 定时批量刷（`@Scheduled` 扫脏 key） | 计数聚合 | 一个周期 |
| ② MQ 链路（业务事件→消费者幂等落库） | 订单类业务事实 | ≈0（持久化+重试+死信） |
| ③ Redis Streams（XADD+消费组） | 不想引 MQ 的轻量解耦 | AOF 档位 |
| ④ 本地内存缓冲攒批 | 超高频微写 | 进程崩全丢（最险） |

秒杀标准链路（闸门型）：`DECR stock:{id}` <0 直接回售罄（挡 99% 流量）→ 抢到发 MQ 回"排队中" → 消费者幂等落订单（唯一键兜重）+ 扣真实库存 → 定时对账 Redis 配额 vs DB 成交数，以 DB 为准。

三个反模式：Pub/Sub 当队列（不持久离线丢）、裸线程异步写 DB（fire-and-forget 进程挂即丢）、省掉对账。
教学归属：四种缓存策略完整版（含 Write-Behind）→ 08-HLD/06-缓存页（未产出，属笔记线）；秒杀 demo 可用 shop 商品库存做后续块。

## 9. 分布式锁·手工版（秒杀演示场，2026-12-19）

**定位**：`synchronized`/`ReentrantLock` 只管单 JVM 内线程互斥，多实例部署要把锁放到 Redis 里争抢。本块 = 手工版三件套的演示场；**生产秒杀仍按 §8 闸门链路（DECR + MQ + 对账），锁不是它的替代**。接口契约 → [shop.md](shop.md) §3。

### 9.1 三件套与坑对照

```java
// 加锁：SET key token NX EX 一条命令原子（拆 SETNX + EXPIRE 两条 = 崩溃留永久死锁）
Boolean ok = redis.opsForValue().setIfAbsent(key, token, ttl);
// 解锁：GET + 比对 + DEL 用 Lua 一次执行（拆开 = check-then-delete 竞态删掉后来者的锁）
```

| 坑 | 现象 | 本仓库的解法 |
|---|---|---|
| ① SETNX/EXPIRE 分两条 | SETNX 后进程崩 → 永久死锁 | `setIfAbsent(key, token, ttl)` 一条原子 |
| ② value 不唯一 + 裸 DEL | 自己锁过期被 B 拿走，释放时删掉 B 的锁 → C 再进来 | token=UUID 每次新生成，Lua 比对一致才 DEL，不一致 WARN `LOCK-SKIP` |
| ③ 不设过期 | 持有者崩溃 → 死锁 | TTL 必带（`app.seckill.lock-ttl`，默认 3s） |
| ④ 本质缺口：业务 > TTL → 双持锁 | 互斥被打破 | **手工版无解**（watchdog 续期自己写全是新坑）→ 这正是引 Redisson 的理由（§1/§5 不引 Redisson 口径不变，真要上单开一块） |

### 9.2 落地件

| 件 | 落点 |
|---|---|
| 原语 | `shop/lock/DistributedLock` 接口 + `RedisDistributedLock`（可注假实现，§4-1）；日志指纹 `LOCK-ACQ` / `LOCK-REL` / `LOCK-SKIP` |
| 编排 | `SeckillServiceImpl`：tryLock → 404/库存校验 → `sleep(delayMs)` → 扣库存 → **finally unlock**；抢锁失败 `BizException(LOCK_BUSY, 409)` 短路（不 unlock 不查库） |
| 端点 | `POST /api/products/{id}/seckill?delayMs=0`：`delayMs`=教学旋钮（0~5000ms），拖长临界区用；DB 兜底 = 扣减走读-改-存，`@Version` 乐观锁拦双持后的丢失更新 |
| 测试 | `RedisDistributedLockTest`（key/token/TTL/Lua）、`SeckillServiceImplTest`（409 短路不 unlock、finally 释放、tryLock→save→unlock 顺序+同 token），mock 不碰真实 Redis |
| bruno | `bruno/shop/4-秒杀抢锁.bru`（引 `{{accessToken}}`） |

### 9.3 双持锁演示剧本（改 TTL=1s 后跑）

1. 终端 A：`seckill?delayMs=3000` → `LOCK-ACQ`，睡 3s，**1s 时锁已静默过期**；
2. 终端 B（约 1.5s 时）：同样请求 → `LOCK-ACQ` 成功 = **双持锁现场**；
3. B 完成 `LOCK-REL`；A 醒来 save → **@Version 抛乐观锁异常（500）= DB 层兜底当场拦下丢失更新**；
4. A 的 unlock → `LOCK-SKIP` WARN = 防误删（坑②解法）生效，没删 B 的锁。

三层分工口诀：**锁挡进程并发（会失效），@Version 挡 DB 丢更新（兜底），生产秒杀用 §8 闸门（正解）**。

## 10. 击穿·互斥锁重建（读路径演示，2026-12-19）

**定位**：与 §9 同一把锁原语、不同用法——分布式锁拿不到就走（防超卖，正确性），击穿锁拿不到就等（防重复回源，性能）。触发现场 = 热点 key 过期瞬间高并发全 miss、全打 DB。

| 拿锁结果 | 动作 |
|---|---|
| 抢到 | **double check** 再读缓存（排队期间可能已被回填）→ 仍 miss 才查 DB + 回填 → finally 释放 |
| 没抢到 | `BREAKDOWN-WAIT`：50ms × 10 轮重读缓存，捡到回填直接返回（全程不碰 DB）；等不到 `BREAKDOWN-GIVEUP` 兜底直查（不回填，回填归锁持有者） |

- 落点：`AnnouncementServiceImpl.getWithMutex`，端点 `GET /api/announcements/{id}/breakdown`（普通 GET 仍是无锁 Cache-Aside，同 key 对比跑）；锁 TTL = `app.announcement.breakdown-lock-ttl`（默认 10s，须 ≥ 最坏回源耗时）；
- 三个口答细节：**double check 是灵魂**——不做则 N 线程排队、前一个刚回填完下一个又直查 DB，锁白加；锁 TTL 必带（坑③同款，防持锁线程挂=死锁）；等待方必须限次+兜底（锁持有者死了不能吊死读请求）；
- 备选方案 = 逻辑过期（value 里塞过期时间、物理永不过期、抢到锁的异步重建，短期返回旧值）——「宁可旧不可停」场景用它，与互斥锁是击穿的标准二选一；
- 演示剧本：`redis-cli DEL announcement:1` 后并发打 breakdown 端点 → 一条 `LOCK-ACQ`+回源+N 条 `BREAKDOWN-WAIT`/`HIT`；同场景打普通 GET 则 N 条全回源（对照）。

## 改动同步提醒

- 改连接配置 / 客户端 / starter → 本文 §1–§3；
- 缓存编排（Cache-Aside 代码）变化 → 本文 §6 + [announcement.md](announcement.md)（公告域）；
- 分布式锁原语/秒杀编排变化 → 本文 §9；
- 击穿互斥锁读路径变化 → 本文 §10 + [announcement.md](announcement.md)；
- 涉及业务接口契约变化 → 同步对应业务文档（[announcement.md](announcement.md)、[shop.md](shop.md) 等）。
