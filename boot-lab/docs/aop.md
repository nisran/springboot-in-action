# AOP 专题：切面实现规格（逐块进场）

> 归属：`boot-lab/docs` · 类型：实现规格 · 更新：2026-11-29
> 上游：[文档地图](README.md) · 业务载体：[shop.md](shop.md) · 笔记口径：docs/interview/04-spring/02-AOP.html
> **本文随功能块增量生长**：每个切面随其代码块进一个大节。

## 1. 已进场切面

| 切面 | Advice 类型 | 切入点 | 行为 |
|---|---|---|---|
| SlowCallAspect | @Around | `execution(* com.esmile..service..*(..))` | >200ms 打 WARN 慢调用告警（@Order(1)） |
| LogAspect | @Around | `@annotation(Loggable)` | 入参/出参/耗时/异常 INFO 日志（@Order(2)） |
| MaskAspect | @AfterReturning | `execution(* com.esmile.shop.service..*(..))` | 对返回的 UserVO 按 @Mask 就地掩码 |
| RateLimitAspect | @Around | `@annotation(RateLimit)` | 方法级滑动窗口计数，超限抛异常 → 429 |

**洋葱序**：SlowCall(@Order=1 外) → Log(@Order=2 内) → Mask(@AfterReturning 默认最低优先级，最内) → 目标方法。外层计时含内层切面开销，才是真实耗时。

## 2. 日志切面

- 自定义注解 `@Loggable`（RUNTIME retention，供切面运行期反射读取），打在想被记录的方法上；
- LogAspect 以 `@annotation(com.esmile.aop.annotation.Loggable)` 精确切入——业务方法只标注解，不写日志代码；
- 控制台指纹：`[AOP日志] 进入/离开/异常 <方法签名> 耗时=…ms`。

## 3. 性能监控切面

- SlowCallAspect 用 `execution()` 按包切**全部** `com.esmile..service..` 方法——与 @Loggable 的按注解切形成两种切入点风格对照：
  - `execution()`：批量覆盖，适合监控类需求（不想逐个方法改代码）；
  - `@annotation`：精确标记，适合业务类需求（只记录关心的调用）。
- 阈值 `THRESHOLD_MS = 200`；超阈值打 WARN：`[AOP监控] 慢调用告警 <方法签名> 耗时=…ms`；
- 验证技巧：服务调用通常远快于 200ms，想手动看到告警可临时把 `THRESHOLD_MS` 改为 0 跑一次测试。

## 4. 数据脱敏切面

- 自定义注解 `@Mask(MaskType)` 打在 **VO 字段**上：`PHONE` 前3后4（138****8000）、`ID_CARD` 前6后4（110101********1234）；
- MaskAspect 用 `@AfterReturning` 在方法正常返回后**就地改写**对象字段——Advice 类型教学点：改返回值**字段**无需替换返回引用，改**引用本身**才必须 @Around；
- 切点覆盖 `com.esmile.shop.service..` 全部方法，但只处理 `instanceof UserVO` 的返回值（其余直接跳过）；
- 控制台指纹：`[AOP脱敏] 返回值已按 @Mask 规则掩码: …`；
- 验证：GET /api/users/1 → `phone=138****0001`、`idCard=110101********1234`。

## 5. 限流切面

- 自定义注解 `@RateLimit(limit, windowSeconds)` 打在方法上，**放行/拒绝在进目标方法前决定**（@Around 先计数再 proceed）；
- 实现：`ConcurrentHashMap<类名#方法名, Deque<时间戳>>` 滑动窗口——每次调用先淘汰滑出窗口的时间戳，再判窗口内数量是否达上限；
- 超限抛 `RateLimitExceededException` → 控制器 `@ExceptionHandler` 转 **429** + `{code: RATE_LIMITED, message}`（错误码统一在 `enums/ErrorCode`）；
- 演示端点：`GET /aop/rate-limit?name=x`（FailDemoService.guarded，1次/2秒），连打第二次 429；
- **注意**：窗口状态在切面实例内存里，跨调用共享——所以限流演示故意不挂在 `placeOrder` 上（会让业务测试同窗口内互相污染）。

### 5.1 教学版定位与生产替代（重要）

本实现是**教学版**，目的是讲清滑动窗口原理与切面放行时机，**不要照搬进生产**。已知弊端：

| # | 弊端 | 后果 |
|---|---|---|
| 1 | 状态只在单机内存 | 多实例各算各的 → 集群实际放行 N×limit |
| 2 | 窗口 Map 永不清理 | key 扩到用户/IP 维度后内存持续膨胀 |
| 3 | `synchronized(窗口)` 粗锁 | 热点方法高并发下限流器自身成瓶颈 |
| 4 | 不区分维度（方法级全局共享） | 单个调用方能把所有人的额度吃光 |
| 5 | 只有拒绝没有策略 | 无 `Retry-After` 头、无排队/降级 |
| 6 | 窗口算法边界突发 | 窗口交界处可能瞬时放行 2×limit |
| 7 | 依赖系统时钟 | NTP 回拨时窗口计算失真（单机影响小） |

生产中按层选择：

| 层次 | 主流方案 |
|---|---|
| 网关层（最常见） | Nginx `limit_req`；Spring Cloud Gateway `RequestRateLimiter` + Redis |
| 分布式应用内 | Redis + Lua（令牌桶/滑动窗口）、Redisson `RRateLimiter` |
| 单机库 | Bucket4j、Guava `RateLimiter`（令牌桶，平滑）、Resilience4j `RateLimiter` |
| 框架级 | Sentinel（流控+熔断+热点参数限流） |

典型布局：**网关挡总量 + 应用内核心接口业务级限流（Redis 共享计数）+ 兜底降级**。

## 6. 开关（application.yml，启动期生效）

```yaml
app:
  aop:
    log:
      enabled: true          # 日志切面（@Loggable）
    slow-call:
      enabled: true          # 慢调用监控（>200ms WARN）
    mask:
      enabled: true          # 数据脱敏（@Mask）
    rate-limit:
      enabled: true          # 限流（@RateLimit）
```

- 实现：`@ConditionalOnProperty(prefix=..., name="enabled", matchIfMissing=true)`——属性缺失时默认开启，配 `false` 则对应切面 Bean 不注册（服务不再被该切面增强，代理可能仅剩事务等其他切面）；
- **启动期生效**：改配置需重启；不要用 `spring.aop.auto=false` 全局关（会把所有 AOP 包括事务一起关掉）；
- 测试：`AopToggleTest` 验证 false 时四个切面 Bean 均不存在。

## 7. 实现约束（MUST）

1. 新切面必须 `@Aspect @Component` + `@ConditionalOnProperty` 开关，并更新 §1/§6；需要排序时显式 `@Order`；
2. 切面只拦 public 非 final 方法——给方法加 private/final 前先想清楚切面要不要跟；
3. Boot 4 无 starter-aop 壳：直接依赖 `org.aspectj:aspectjweaver`（**compile scope**，runtime 会把 AspectJ API 挡在编译类路径外）；自动配置 AopAutoConfiguration 仍在 spring-boot-autoconfigure，依赖进 classpath 即生效。

## 8. 改动同步提醒

- 切面/注解/切入点/开关变化 → 本文 §1–§6 与 bruno 断言（同一 PR）。
