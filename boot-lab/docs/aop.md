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

## 5. 开关（application.yml，启动期生效）

```yaml
app:
  aop:
    log:
      enabled: true          # 日志切面（@Loggable）
    slow-call:
      enabled: true          # 慢调用监控（>200ms WARN）
    mask:
      enabled: true          # 数据脱敏（@Mask）
```

- 实现：`@ConditionalOnProperty(prefix=..., name="enabled", matchIfMissing=true)`——属性缺失时默认开启，配 `false` 则对应切面 Bean 不注册（服务不再被该切面增强，代理可能仅剩事务等其他切面）；
- **启动期生效**：改配置需重启；不要用 `spring.aop.auto=false` 全局关（会把所有 AOP 包括事务一起关掉）；
- 测试：`AopToggleTest` 验证 false 时三个切面 Bean 均不存在。

## 6. 实现约束（MUST）

1. 新切面必须 `@Aspect @Component` + `@ConditionalOnProperty` 开关，并更新 §1/§5；需要排序时显式 `@Order`；
2. 切面只拦 public 非 final 方法——给方法加 private/final 前先想清楚切面要不要跟；
3. Boot 4 无 starter-aop 壳：直接依赖 `org.aspectj:aspectjweaver`（**compile scope**，runtime 会把 AspectJ API 挡在编译类路径外）；自动配置 AopAutoConfiguration 仍在 spring-boot-autoconfigure，依赖进 classpath 即生效。

## 7. 改动同步提醒

- 切面/注解/切入点/开关变化 → 本文 §1–§5 与 bruno 断言（同一 PR）。
