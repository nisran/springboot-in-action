# cloud-lab · Spring Cloud 教学演练场

服务 [06-SpringCloud](../../docs/interview/04-spring/06-SpringCloud.html) 章教学线：面试笔记讲过的组件（LoadBalancer / OpenFeign / Sentinel）都落成可跑的 demo。约束是**没有真实环境**——没有 Nacos、没有 Sentinel Dashboard、没有其他服务器。

## 1. 拓扑：无注册中心的负载均衡

```yaml
# application.yml
spring.cloud.discovery.client.simple.instances.stock-service:
  - uri: http://localhost:8081
  - uri: http://localhost:8082
```

- **SimpleDiscoveryClient**：Spring Cloud 自带的静态实例表，替代注册中心（NoopDiscoveryClient 之外的零依赖方案）。
- **同一个 jar 起两份**（`--server.port=8081/8082`）就是 stock-service 的两个实例——既是提供方又互为消费方。
- LoadBalancer 默认 **RoundRobin**，响应里的 `port` 字段用来肉眼验证轮询。

## 2. 快速开始

```bash
mvn -f cloud-lab/pom.xml package
java -jar target/cloud-lab-0.0.1-SNAPSHOT.jar --server.port=8081
java -jar target/cloud-lab-0.0.1-SNAPSHOT.jar --server.port=8082
# 任意实例上连打 /cloud/feign/call，看 port 字段 8081↔8082 交替
```

接口用例在 [cloud-lab/bruno](../bruno/)（**独立集合**，与 boot-lab/bruno 互不掺和），按文件夹跑：`run lb-feign --env Local`。

## 3. 端点清单

| 端点 | 演示 |
|---|---|
| `GET /cloud/stock/info` | 提供方基准现场（响应带实例端口） |
| `GET /cloud/feign/call` | Feign 声明式调用（自动集成 LoadBalancer） |
| `GET /cloud/lb/rest` | `@LoadBalanced` RestTemplate 手动 LB，与 Feign 对照 |
| `GET /cloud/sentinel/web/flow` | 拦截器埋点限流：QPS=2，第 3 个起 429 `{code,message}` |
| `GET /cloud/sentinel/res/order` | `@SentinelResource` 流控：QPS=2，被挡走 `blockHandler` |
| `GET /cloud/sentinel/res/flaky?fail=` | 异常比例熔断 + `fallback` 兜业务异常（见 §4） |

`/cloud/**` 是教学演示端点，不受 RESTful 铁律约束（同 boot-lab 的 `/oom` `/cpu`）。

## 4. Sentinel

规则在 `SentinelConfig` **代码初始化**（无 Dashboard/Nacos；真实项目接 Nacos 动态数据源，改完推送、重启不丢）：

| 资源 | 规则 | 要点 |
|---|---|---|
| `order` | FlowRule QPS=2 | 与埋点靠**资源名字符串匹配** |
| `/cloud/sentinel/web/flow` | FlowRule QPS=2 | web 入口资源名 = 请求路径（官方 CommonFilter 同款） |
| `flaky` | Degrade 异常比例 >50%，minRequestAmount=4，10s 窗口，熔断 5s | |

**熔断状态机演示脚本**（curl 或 Bruno sentinel 文件夹）：

```
1. ?fail=true ×4        → fallback 兜底，异常照常计数 → 熔断 Open
2. 不带 fail 连打        → 全走 blockHandler（blockHandler 优先级高于 fallback）
3. 等 6s 后探测失败      → Half-Open 探测异常 → 重新 Open
4. 等 6s 后探测成功      → 恢复 Closed，返回 ok
```

埋点位置对照（面试"四处埋点"）：web 入口 = `SentinelWebInterceptor`（自写 `SphU.entry`，~20 行，官方 adapter 原理）；方法级 = `@SentinelResource`（`SentinelResourceAspect` 切面代劳 entry/exit）。

## 5. 已知取舍

- 规则写死在构造器里——教学取舍，见上"真实项目接动态数据源"。
- 拦截器 429 的 body 是手拼 JSON——不复用 boot-lab 错误处理链，保持模块自包含。
- **拦截器放行 ≠ 请求有落点**：初版 web/flow 没配 Controller，前 2 个请求穿过去后 404——限流挡的是"入口"，不是"路由"。
- 版本：Boot 4.1.3 + Spring Cloud **2025.1.5**（Boot 4.1 要 Oakwood 2025.1.2+）；SCA starter 不用（SCA 2025.1.0.0 只认 Boot 4.0.x，会分叉基线）。
