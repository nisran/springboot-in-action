# AOP 专题：切面实现规格（逐块进场）

> 归属：`boot-lab/docs` · 类型：实现规格 · 更新：2026-11-29
> 上游：[文档地图](README.md) · 业务载体：[shop.md](shop.md) · 笔记口径：docs/interview/04-spring/02-AOP.html
> **本文随功能块增量生长**：每个切面随其代码块进一个大节。

## 1. 已进场切面

| 切面 | Advice 类型 | 切入点 | 行为 |
|---|---|---|---|
| LogAspect | @Around | `@annotation(Loggable)` | 入参/出参/耗时/异常 INFO 日志 |

## 2. 日志切面

- 自定义注解 `@Loggable`（RUNTIME retention，供切面运行期反射读取），打在想被记录的方法上；
- LogAspect 以 `@annotation(com.esmile.aop.annotation.Loggable)` 精确切入——业务方法只标注解，不写日志代码；
- 控制台指纹：`[AOP日志] 进入/离开/异常 <方法签名> 耗时=…ms`；
- 洋葱序（随切面增多更新）：LogAspect → 目标方法。

## 3. 实现约束（MUST）

1. 新切面必须 `@Aspect @Component`；需要排序时显式 `@Order` 并更新 §1；
2. 切面只拦 public 非 final 方法——给方法加 private/final 前先想清楚切面要不要跟；
3. Boot 4 无 starter-aop 壳：直接依赖 `org.aspectj:aspectjweaver`（**compile scope**，runtime 会把 AspectJ API 挡在编译类路径外）；自动配置 AopAutoConfiguration 仍在 spring-boot-autoconfigure，依赖进 classpath 即生效。

## 4. 改动同步提醒

- 切面/注解/切入点变化 → 本文 §1/§2 与 bruno 断言（同一 PR）。
