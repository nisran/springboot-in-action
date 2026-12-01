# MVC 专题：请求级拦截器（requestId / 访问日志）

> 归属：`boot-lab/docs` · 类型：实现规格 · 更新：2026-12-01
> 上游：[文档地图](README.md) · 业务载体：[shop.md](shop.md) · 笔记口径：`docs/interview/04-spring/05-SpringMVC.html`
> **本文随功能块增量生长**：requestId（块 1）→ 访问日志（块 2）→ 幂等（后续章节）。

## 1. 拦截器清单

包：`com.esmile.web.interceptor`；注册：`com.esmile.web.config.WebMvcConfig`。

| 拦截器 | order | 路径 | 行为 | 状态 |
|---|---|---|---|---|
| RequestIdInterceptor | 0 | `/**`，排除 `/actuator/**` | 透传/生成 `X-Request-Id`，写 MDC + 响应头；结束时清 MDC | 块 1 |
| AccessLogInterceptor | 10 | `/**`，排除 `/actuator/**`、`/error` | 每请求一行 `[API] METHOD URI -> status in Nms` | 块 2 |
| IdempotencyInterceptor | 20 | `POST /api/orders` | `Idempotency-Key` 抢键，重复 409 | 后续章节（待实施） |

`order` 留间隔（0/10/20）：新增拦截器插中间不用改号。

## 2. requestId

| 项 | 规格 |
|---|---|
| header | `X-Request-Id` |
| MDC key | `requestId` |
| 生成 | UUID 去连字符（32 位 hex） |
| 校验 | 1–64 字符，`[A-Za-z0-9._-]`；缺失或非法 → 重新生成（不信任客户端） |
| 写入 | `preHandle`：request attribute + MDC + 响应头 |
| 清理 | `afterCompletion`：`MDC.remove("requestId")` |
| `/error` | 从 request attribute 复用，不重复生成 |

错误体维持 `{code,message}`，不重复放 `requestId`；链路 ID 一律看响应头 `X-Request-Id`（2026-12-01 拍板）。

为什么叫 requestId 不叫 traceId：`traceId` 是 Micrometer/OTel 的保留 MDC key，格式受 W3C 约束；requestId 要全量、可被客户端透传、写响应头，语义是请求关联。

| 形态 | 做法 | 适用 |
|---|---|---|
| 单 ID | 只有 requestId，日志靠它串 | 单体、未接追踪（现状） |
| 分开 | 网关 requestId + tracing traceId，日志两个都打 | 微服务、标准 APM（大厂默认） |
| 展示合并 | 响应头 `X-Request-Id` 直接用 root traceId | 工单 ID 直接跳 APM |

后续接 Micrometer Tracing：只增 `traceId/spanId`，不改本拦截器；**明确不做** traceparent 解析与 `@Async` MDC 跨线程（后续用 TaskDecorator 补）。

## 3. 访问日志

- 一行一请求，INFO：`method + URI + status + 耗时`；**不落库**——访问日志进日志系统（ELK/Loki/云日志），审计（谁改了什么）才建表，两者别混；
- 状态码取 `response.getStatus()`，不靠 `ex` 参数：`afterCompletion` 的 ex 只带未被异常解析器处理的异常，被 `@ExceptionHandler` 处理掉的是 `null`；
- URI 只取 `getRequestURI()`，不带 query（避免敏感参数入日志）；
- requestId 由 `logging.pattern.level` 的 `%X{requestId:-}` 统一带出，消息体不重复拼；
- 日志级别即开关：关访问日志改 `logging.level.com.esmile.web.interceptor.AccessLogInterceptor=OFF`，不新增自定义配置项。

## 4. 注册与顺序

```java
registry.addInterceptor(requestIdInterceptor)
        .addPathPatterns("/**").excludePathPatterns("/actuator/**").order(0);
registry.addInterceptor(accessLogInterceptor)
        .addPathPatterns("/**").excludePathPatterns("/actuator/**", "/error").order(10);
```

- `afterCompletion` **逆序**执行：accessLog(10) 先、requestId(0) 后 → 日志还能拿到 MDC，最后由 requestId 清理；
- 幂等(20) 必须注册在 accessLog **之后**：它 `preHandle` 短路 409 时，只有已成功执行 preHandle 的拦截器才会收到 afterCompletion，accessLog 在前面才能记下这次 409；
- 拦截器必须是容器 Bean，由 `WebMvcConfig` 注入后注册，禁止 `new`（否则依赖注入为 null）。

## 5. 边界与反例

| 想做的事 | 为什么不行 | 正确落点 |
|---|---|---|
| 改请求/响应 body、验签、压缩 | 流已读，拦截器拿不到原始 body | Filter + `ContentCachingRequestWrapper` |
| 统一响应体包装 | `postHandle` 对 `@ResponseBody` 太晚，body 已在 `handle()` 写回 | `ResponseBodyAdvice` |
| 接 Filter 层异常 | 异常没进 DispatcherServlet | Filter 自己 try-catch |
| 认证授权当安全层 | 路径匹配与注解控制器可能不一致 | Spring Security（官方推荐） |
| 方法级耗时 / Service 内部调用 | 拦截器只知道 Handler 边界 | AOP（`SlowCallAspect`） |
| 异步请求清理 MDC | 原线程 preHandle 返回后即结束，回调线程不同 | `AsyncHandlerInterceptor` / TaskDecorator（后续） |

网关补充：Spring Cloud Gateway 用 `GlobalFilter` 生成/透传 `X-Request-Id`（无内置自动生成）；下游服务仍需要本拦截器做 **MDC 绑定/清理 + 缺失兜底**。网关是 WebFlux，`HandlerInterceptor` 在网关不生效。

## 6. 实现约束（MUST）

1. 拦截器只做上下文、短路、日志；不查库、不发消息、不写业务规则；
2. 不处理 body；需要改 body 一律 Filter；
3. 新增/删除/调整顺序、路径 → 同步本文 §1/§4 与 `docs/README.md` 路由；
4. requestId 不信任客户端：必须长度/字符集校验，非法重新生成；
5. `afterCompletion` 必须清理本拦截器写入的 MDC/ThreadLocal，禁止只 put 不 remove；
6. 访问日志不落库；审计另建表走业务；
7. `logging.pattern.level` 与 requestId 输出耦合（`%X{requestId:-}`），改动同步本文；
8. 幂等键存储走 `IdempotencyStore` 接口（后续章节实施），内存实现只用于教学，生产换 Redis 不动拦截器。

## 7. 未实施（只文档）

- 幂等（后续章节）：`Idempotency-Key`，键 = `method + path + key`，TTL 10 分钟，重复 409 `IDEMPOTENT_REPLAY`，失败（status >= 400）释放；不重放上次响应体。
- 鉴权/权限/租户/限流/灰度：归 Security / 网关 / Sentinel，本模块不落代码（理由见 05 章 §04.1）。

## 8. 改动同步提醒

- 拦截器增删/顺序/路径 → 本文 + `docs/README.md` + 05 章笔记（教学相关时）；
- requestId 语义/格式/头名 → 本文 + 05 章；
- 访问日志字段/级别/日志模式 → 本文；
- 幂等契约 → 本文 + [shop.md](shop.md) §3/§6 + bruno 断言。
