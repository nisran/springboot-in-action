# Spring Boot 模块 JWT 认证方案（PRD 总纲）

> 状态：**✅ 已确认（2026-11-16 评审通过，按 M1→M5 实施）** · v2.4（2026-12-09 黑名单读缓存 Caffeine read-through；2026-12-08 Q7 修订：RT 改走请求体 · Q3 修订：黑名单持久化改 PG；2026-12-07：jjwt 0.13.0 · Q9 保护范围 · Q10 错误体）
> 文档地图：**[README.md](README.md)** —— 本文只回答 **Why 与范围**；实现细节在三份专题文档：
> Token 层 → [jwt.md](jwt.md) · 认证授权层 → [spring-security.md](spring-security.md) · 数据层 → [jpa.md](jpa.md)

---

## 目录

1. [背景与目标](#1-背景与目标)
2. [总体架构与技术选型](#2-总体架构与技术选型)
3. [Token 设计摘要](#3-token-设计摘要)
4. [认证与授权流程](#4-认证与授权流程)
5. [异常场景契约](#5-异常场景契约)
6. [包结构总览](#6-包结构总览)
7. [配置总览](#7-配置总览)
8. [API 契约](#8-api-契约)
9. [安全性考量](#9-安全性考量)
10. [测试计划](#10-测试计划)
11. [实施步骤](#11-实施步骤)
12. [决策记录（已确认）](#12-决策记录已确认)

---

## 1. 背景与目标

`boot-lab` 模块目前只有 Web、Validation 等基础演示代码，没有任何认证能力。本方案为该模块补齐一套**标准的 JWT 认证体系**，作为后续演示和扩展的基座。

| # | 目标 | 说明 |
|---|------|------|
| G1 | 标准 JWT 双令牌机制 | Access（短效）+ Refresh（长效）；AT 走 `Authorization` 头，RT 走请求体 |
| G2 | 全局接入 Spring Security | 认证逻辑挂在 Security 过滤器链上，对**所有**请求统一生效，业务代码零侵入 |
| G3 | 全局可获取用户与权限 | 任意层级（Controller / Service / 异步线程等）都能拿到当前登录用户和权限 |
| G4 | 无状态（Stateless） | 不使用 HttpSession，水平扩展不需要 Session 共享 |
| G5 | 统一的 401/403 JSON 响应 | 认证失败、权限不足返回结构一致的 JSON + 错误码 |
| G6 | 服务端真失效 | 登出即失效 + Refresh 复用检测（盗用撤销整条链），黑名单**落 PG**——重启不丢、多实例天然共享（Q3 2026-12-08 修订） |

**非目标（本期不做）**：OAuth2 授权服务器 / 第三方登录 / SSO；多租户；细粒度数据权限；**Redis 本期不引入**（黑名单复用既有 PG 落库，Q3 修订；黑名单只有单一消费方，不值得为此新增中间件）。

---

## 2. 总体架构与技术选型

| 项目 | 选择 | 版本 | 说明 |
|------|------|------|------|
| 安全框架 | Spring Security | 随 Boot 4.1.3 → 7.0.x | SecurityFilterChain + Lambda DSL |
| JWT 库 | **jjwt**（api/impl/jackson） | **0.13.0** | ✅ 决策 Q1（2026-12-07 由 0.11.5 修订） |
| 签名算法 | **HS256**，密钥 ≥ 256 bit | — | ✅ 决策 Q5 |
| 黑名单存储 | **PG**（`users.tokens_valid_after` 列 + `token_blacklist` 表） | — | ✅ 决策 Q3（2026-12-08 修订，原 Caffeine 本地缓存） |
| 用户存储 | **JPA + PostgreSQL** | 随 Boot 管理 | ✅ 决策 Q4（本期引入数据库） |
| 测试数据库 | H2（PG 兼容模式，test scope） | 随 Boot 管理 | [jpa.md §6](jpa.md#6-测试h2-替身) |
| 密码存储 | BCrypt | — | Spring Security 事实标准 |
| 会话策略 | STATELESS | — | 不创建/使用 HttpSession |

> **jjwt 0.13.0 口径**：0.12+ 新 API（`Jwts.parser().verifyWith(key)…parseSignedClaims()`）；时间参数仍收 `java.util.Date`（用 `Date.from(instant)` 转换）。jjwt-jackson 内部走 Jackson 2，与 Boot 4 的 Jackson 3（`tools.jackson`）并存无冲突；官方 Jackson 3 适配尚未发布（jwtk/jjwt#1029）。

```
客户端                        boot-lab 模块
──────                        ─────────────────────────────────────────────
                              ┌──────────────── SecurityFilterChain ──────┐
 POST /api/auth/login         │                                            │
 {username, password}  ─────▶ │  AuthController → AuthenticationManager    │
                              │        → DaoAuthenticationProvider         │
 ◀──── accessToken +          │        → UserDetailsService(JPA + PG)      │
       refreshToken           │        → BCrypt 校验 → TokenService 签发   │
                              │                                            │
 GET /api/xxx                 │  ┌─ JwtAuthenticationFilter                │
 Authorization: Bearer <at> ─▶│  │  1. 解析 Bearer token（验签/过期/类型）  │
      │  │  2. 黑名单检查 jti + 用户级链撤销         │──▶ Caffeine→PG
      │  │  3. 构造 Authentication(含权限)           │
      │  │  4. 写入 SecurityContextHolder            │
      │  └─▶ 业务 Controller（@PreAuthorize 可用） │
      │                                            │
 POST /api/auth/refresh       │  AuthController → TokenService             │
 {"refreshToken":"<rt>"}─────▶│  验 type=refresh → 复用检测 → 签发新 token │──▶ Caffeine→PG
 ◀──── 新 accessToken(+rt)    │                                            │
                              │        ↕ JPA                               │
                              │  PostgreSQL（users / user_roles / token_blacklist）│
                              └────────────────────────────────────────────┘
```

核心思想：**JwtAuthenticationFilter 是全局认证入口**（"翻译官"），把请求头里的 JWT 翻译成标准 `Authentication` 放进 `SecurityContextHolder`；此后授权判定、`@PreAuthorize`、全局取用户全是 Spring Security 原生能力，业务代码零侵入。

---

## 3. Token 设计摘要

> 机制详解（claims 表、签名密钥、签发/解析代码、旋转/复用检测/黑名单三类记录）→ **[jwt.md](jwt.md)**

| | Access Token | Refresh Token |
|---|---|---|
| 用途 | 访问业务接口 | 仅换新令牌 |
| 有效期 | **30 分钟**（`jwt.access-token-ttl`） | **7 天**（`jwt.refresh-token-ttl`） |
| 传输 | `Authorization: Bearer <accessToken>` | 请求体 `{ "refreshToken": "…" }`（仅 refresh / logout 使用） |
| 携带 roles | ✅（签发时刻快照） | ❌（刷新时从 PG 重载最新角色） |

刷新策略（✅ 决策 Q2）：**旋转 + 复用检测 + 链撤销** —— 每次刷新双双换新；RT 单次使用；旧 RT 再现 = 盗用信号 → 用户级链撤销。机制见 [jwt.md §3](jwt.md#3-生命周期刷新撤销与黑名单)。

---

## 4. 认证与授权流程

### 4.1 登录

```mermaid
sequenceDiagram
    participant C as 客户端
    participant A as AuthController
    participant AM as AuthenticationManager
    participant U as UserDetailsService(JPA+PG)
    participant T as TokenService
    C->>A: POST /api/auth/login (permitAll)
    A->>AM: authenticate(username, password)
    AM->>U: loadUserByUsername
    U-->>AM: LoginUser(BCrypt 密码、角色、enabled)
    AM-->>A: 通过(或 BadCredentials / Disabled)
    A->>T: 签发 AT + RT
    A-->>C: 200 {accessToken, refreshToken, expiresIn}
```

### 4.2 访问受保护接口

`JwtAuthenticationFilter`（挂在用户名密码 Filter 之前）：取 Bearer → 验签/验期/验 `token_type=access` → 黑名单 + 链撤销检查（[jwt.md §3](jwt.md#3-生命周期刷新撤销与黑名单)）→ 构造 Authentication 写入 SecurityContext → 授权规则/`@PreAuthorize` 判定 → Controller。
**设计原则**：Filter 只翻译不拦截；失败静默降级，错误码经 request attribute 传给 EntryPoint 统一出口。全链路实现 → [spring-security.md §3–4](spring-security.md#3-本项目过滤器链设计)。

### 4.3 刷新

```mermaid
sequenceDiagram
    participant C as 客户端
    participant A as AuthController
    participant T as TokenService
    participant B as 黑名单(PG)
    participant U as UserRepository(PG)
    C->>A: POST /api/auth/refresh {refreshToken}
    A->>T: parseRefreshToken(验签/过期/token_type)
    alt 校验失败
        A-->>C: 401 REFRESH_INVALID
    else 复用（已用表中存在该 jti）
        A->>B: revokeUserFrom(userId, now) 链撤销
        A-->>C: 401 REFRESH_REUSE_DETECTED → 跳登录页
    else 首次使用
        A->>B: markRefreshUsed(jti)
        A->>U: 重查最新角色/禁用状态
        A->>T: 旋转签发新 AT + 新 RT
        A-->>C: 200 新 token 对
    end
```

### 4.4 登出（服务端真失效）

客户端携 `Authorization`（AT）头 + 请求体 `{refreshToken}` 调 `POST /api/auth/logout` → 两个 `jti` 写入 PG `token_blacklist` 表（expires_at = 各自到期时刻）+ RT 登记已用 → 旧 AT `401 TOKEN_REVOKED`、旧 RT `401 REFRESH_INVALID`，**即刻生效，重启后依然生效**（Q3 修订）。机制与调用链 → [jwt.md §3.4](jwt.md#34-登出调用链)。

---

## 5. 异常场景契约

> 错误的产生与转换逻辑 → [spring-security.md](spring-security.md)；对外格式以此表为准。

| 场景 | HTTP | `code` | 触发点 |
|---|:---:|---|---|
| 未携带 token 访问受保护接口 | 401 | `UNAUTHORIZED` | EntryPoint |
| Access Token 过期 | 401 | `TOKEN_EXPIRED` | Filter → EntryPoint |
| 签名不合法 / 格式错误 | 401 | `TOKEN_INVALID` | Filter → EntryPoint |
| 用 Refresh Token 访问业务接口 | 401 | `TOKEN_TYPE_MISMATCH` | Filter（token_type 校验） |
| 已登出 / 被链撤销的 token | 401 | `TOKEN_REVOKED` | Filter（黑名单检查） |
| 用户名/密码错误 | 401 | `BAD_CREDENTIALS` | AuthService |
| 账号已禁用 | 401 | `USER_DISABLED` | AuthService（DisabledException） |
| Refresh Token 无效/过期/类型错 | 401 | `REFRESH_INVALID` | AuthService |
| Refresh Token 复用（盗用信号） | 401 | `REFRESH_REUSE_DETECTED` | AuthService → 链撤销 |
| refresh/logout 请求体缺失或 refreshToken 空白 | 400 | `VALIDATION_FAILED` | AuthExceptionHandler（`@NotBlank`） |
| 已认证但权限不足 | 403 | `ACCESS_DENIED` | AccessDeniedHandler |

统一响应体（Q10，与业务错误同形）：`{ "code": "TOKEN_EXPIRED", "message": "..." }` —— `code` 为大写错误码字符串，HTTP 状态码单独表达 401/403。旧五字段样例（数字 code + `error`/`path`/`timestamp`）已废弃。

---

## 6. 包结构总览

新增代码收敛在 `com.esmile.auth`，与既有 `shop` 等包并列；主类追加 `@ConfigurationPropertiesScan`。

**用户体系复用 shop（Q8，2026-11-28 提前落地）**：`UserEntity`（含 password/enabled/phone/id_card）、`UserRepository`、`AppRole`、种子 `DataInitializer`、`PasswordEncoderConfig` 均留在 `com.esmile.shop`，auth 包不复制、不搬移，只做桥接。

```
com.esmile.auth/
├── AuthController.java                   # PRD §8 四接口
├── config/    SecurityConfig · JwtProperties
├── controller/dto/  LoginRequest · TokenResponse · UserInfo
├── filter/    JwtAuthenticationFilter    # spring-security.md §4
├── handler/   RestAuthenticationEntryPoint · RestAccessDeniedHandler   # spring-security.md §8
│             AuthExceptionHandler        # auth 专属 @RestControllerAdvice（不扩 shop advice 包范围）
├── model/     LoginUser · AccessClaims   # LoginUser 映射来源 jpa.md §3
├── entity/    TokenBlacklistEntity        # token_blacklist 表（jti 级黑名单，Q3 修订）
├── repository/ TokenBlacklistRepository
├── service/   AuthService · TokenService(jwt.md §2)
│             TokenBlacklistService · PgTokenBlacklist(jwt.md §3)
│               # cutoff 落 shop.UserEntity.tokens_valid_after（users 表归 shop，Q8 桥接不搬移）
├── user/      DatabaseUserDetailsService # 桥接 shop.UserRepository，jpa.md §3
└── support/   AuthContext(spring-security.md §7) · AuthErrorCode · AuthApiException
               AuthErrorAttributes · AuthErrorResponseWriter
```

**分层原则**：只有 `TokenService` 直接依赖 jjwt；黑名单只经 `TokenBlacklistService` 接口；用户只经 `UserDetailsService`/`UserRepository`——替换任何底层实现只动对应一个类。

---

## 7. 配置总览

```yaml
spring:
  datasource:
    url: jdbc:postgresql://${PG_HOST:localhost}:5432/${PG_DB:springboot_in_action}
    username: ${PG_USER:postgres}
    password: ${PG_PASSWORD:postgres}
  jpa:
    hibernate:
      ddl-auto: update          # 教学演示；生产 Flyway（jpa.md §6.1）
    open-in-view: false

jwt:
  secret: ${JWT_SECRET:ZGV2LW9ubHktc2VjcmV0LWtleS1tdXN0LWJlLTI1Ni1iaXRzLWxvbmch}
  issuer: springboot-in-action
  access-token-ttl: 30m
  refresh-token-ttl: 7d
  blacklist-cache-ttl: 5s        # 读缓存 TTL（跨实例不一致窗口上限）
```

字段详解：datasource / ddl-auto / OSIV → [jpa.md §5](jpa.md#5-配置详解)；secret 校验与密钥管理 → [jwt.md §2.2](jwt.md#22-密钥管理)。

---

## 8. API 契约

### 8.1 登录 `POST /api/auth/login`（permitAll）

请求 `{ "username": "admin", "password": "123456" }` →
成功 200 `{ "accessToken": "…", "refreshToken": "…", "tokenType": "Bearer", "expiresIn": 1800 }`；
失败 401：`BAD_CREDENTIALS` / `USER_DISABLED`。

### 8.2 刷新 `POST /api/auth/refresh`（permitAll）

请求体 `{ "refreshToken": "<rt>" }`（缺失/空白 → 400 `VALIDATION_FAILED`）→
成功 200：同 8.1 结构（两个 token 均新签发）；失败 401：`REFRESH_INVALID` / `REFRESH_REUSE_DETECTED`（前端跳登录页）。

### 8.3 当前用户 `GET /api/auth/me`（需认证）

请求头 `Authorization: Bearer <at>` → 200 `{ "userId": "1002", "username": "admin", "roles": ["ROLE_ADMIN"] }`

### 8.4 登出 `POST /api/auth/logout`（需认证）

请求头 `Authorization: Bearer <at>` + 请求体 `{ "refreshToken": "<rt>" }` → `204 No Content`；此后旧 AT → `TOKEN_REVOKED`、旧 RT → `REFRESH_INVALID`。

### 8.5 权限演示 `GET /api/admin/dashboard`（`@PreAuthorize("hasRole('ADMIN')")`）

`ROLE_USER` → 403 `ACCESS_DENIED`；`ROLE_ADMIN` → 200，body：

```json
{ "username": "admin", "asyncUsername": "admin" }
```

`username` = `AuthContext.requireCurrentUser()` 同步取值；`asyncUsername` = `@Async("eventExecutor")`
（`DelegatingSecurityContextAsyncTaskExecutor` 传播上下文）在异步线程取值。匿名 → 401 `UNAUTHORIZED`。

---

## 9. 安全性考量

| # | 风险 | 措施 |
|---|---|---|
| S1 | 密钥泄露 | 环境变量注入；不入 Git；≥256bit 启动校验 |
| S2 | 算法混淆 | 解析显式限定 HS256，不读 token 自带 alg |
| S3 | 两类 token 冒用 | `token_type` claim 双向强校验 |
| S4 | 无限续期 | Access 短效 + 刷新时从 PG 重载最新角色 |
| S5 | 敏感信息泄露 | claims 仅放 userId/username/roles（JWT 不加密） |
| S6 | CSRF | Header 传 token、无 Cookie 会话 → 关闭（STATELESS 标准做法） |
| S7 | 传输窃听 | 生产强制 HTTPS |
| S8 | 时钟偏移 | 60 秒 clock skew |
| S9 | 暴力破解登录 | 本期不处理；生产网关限流 + 失败锁定 |
| S10 | 登出残留 | ✅ 已解决：jti 黑名单登出即失效；RT 复用触发链撤销 |
| S11 | 黑名单随重启/多实例失效 | ✅ Q3 修订（2026-12-08）解决：黑名单落 PG，重启不丢、多实例天然共享；**读缓存（2026-12-09）**：`CachedTokenBlacklist` 在 PG 前做 Caffeine read-through（TTL 5s 可配），单实例写穿即时，跨实例 ≤TTL 有界窗口 |

---

## 10. 测试计划（15 条 · MockMvc + spring-security-test）

测试库用 H2（PG 兼容模式）替换 PG（[jpa.md §6](jpa.md#6-测试h2-替身)）；过期 token 构造不 sleep（TTL 配负值或反射）。

| # | 用例 | 期望 | # | 用例 | 期望 |
|---|---|---|---|---|---|
| T1 | 正确账密登录 | 200 · 双 token · expiresIn=1800 | T9 | 用 Access Token 调 refresh | 401 · REFRESH_INVALID |
| T2 | 错误密码登录 | 401 · BAD_CREDENTIALS | T10 | 有效 RT 刷新 | 200 · 新 token 可用且不同 |
| T3 | 禁用账号登录 | 401 · USER_DISABLED | T11 | 已用 RT 再次刷新 | 401 · REFRESH_REUSE_DETECTED；其新旧 token 全部 401 |
| T4 | 无 token 访问 /me | 401 · UNAUTHORIZED | T12 | logout 后旧 AT / 旧 RT | 401 · TOKEN_REVOKED / REFRESH_INVALID |
| T5 | 有效 AT 访问 /me | 200 · 用户角色正确 | T13 | ROLE_USER 访问 admin 接口 | 403 · ACCESS_DENIED |
| T6 | 篡改签名 token | 401 · TOKEN_INVALID | T14 | ROLE_ADMIN 访问同一接口 | 200 |
| T7 | 过期 Access Token | 401 · TOKEN_EXPIRED | T15 | Service 层 AuthContext 取值 | 与登录用户一致 |
| T8 | 用 RT 调业务接口 | 401 · TOKEN_TYPE_MISMATCH | | 黑名单持久化行为 | PgTokenBlacklist 单测覆盖（H2）；「重启后旧 token 仍失效」8081 手工验证 |

---

## 11. 实施步骤（执行清单 · 2026-12-07）

> **交接约定**：一次只做一块，完成停下等 review，通过后 commit 再进下一块；文档与实际不符 → 停下报告，不自行改设计。每块结束按 [README §3](README.md#3-同步路由表改了什么--必须同步哪些文档) 同步文档。
> 环境：mvn 用绝对路径 `~/.sdkman/candidates/maven/current/bin/mvn -f boot-lab/pom.xml ...`；测试一律 H2；Bruno 只按文件夹跑，绝不跑全集合（`jvm/` 的 OOM 请求会把应用打死）；8081 临时实例用完必停。

| 块 | 任务 | 新增文件 | 验证 | 停点 |
|---|---|---|---|---|
| **M1 依赖与配置** | pom 加 `starter-security` / jjwt 0.13.0 三件套 / `caffeine` / `spring-security-test`(test)；`JwtProperties`（绑定期校验 secret Base64 解码 ≥32 字节）；application.yml 增 `jwt:` 段；主类补 `@ConfigurationPropertiesScan`；**同块落最小 SecurityConfig（STATELESS + CSRF off + 全 permitAll），否则 starter-security 默认链会让既有测试全红**（锁紧推迟到 M4） | `auth/config/JwtProperties`、`auth/config/SecurityConfig`（临时全放行） | `mvn test` 全绿；应用启动连上 PG | review → commit |
| **M2 用户体系** | `LoginUser`（implements UserDetails，userId 字符串化进 sub）+ `DatabaseUserDetailsService`（桥接 `shop.UserRepository`，查无抛 `UsernameNotFoundException`）；`DataInitializer` 追加 disabled 种子（enabled=false，密码同 123456，幂等） | `auth/model/LoginUser`、`auth/user/DatabaseUserDetailsService` | H2 集成测试：admin 加载角色/密码正确；disabled 账号 `isEnabled=false` | review → commit |
| **M3 Token 与黑名单** | `TokenService`（**全模块唯一直接依赖 jjwt 的类**）+ `AccessClaims`；`TokenBlacklistService` 接口 + `CaffeineTokenBlacklist` 三张表（revokedJti / usedRefresh 按剩余寿命淘汰、userCutoff 固定 8 天、maximumSize 100_000；**M4 已由 PG 版替换，见下**） | `auth/model/AccessClaims`、`auth/service/TokenService`、`auth/service/TokenBlacklistService`、`auth/service/CaffeineTokenBlacklist` | 单测：往返一致、过期（负 TTL 构造不 sleep）、篡改、token_type、iss；黑名单淘汰（注入假 Ticker） | review → commit |
| **M4 安全链路与接口** | SecurityConfig 完整版（Q9 白名单 + `anyRequest().authenticated()` + `addFilterBefore(UsernamePasswordAuthenticationFilter.class)` + `@EnableWebSecurity` + `@EnableMethodSecurity` + AuthenticationManager bean）；`JwtAuthenticationFilter`（只翻译不拦截）；两个 401/403 Handler 输出 `{code,message}`；`AuthController` 四接口 + `AuthExceptionHandler`；既有 shop 测试补 `@WithMockUser`；Bruno 新增 `auth/` 文件夹 + `environments/Lab.bru`（baseUrl=8081）；**黑名单持久化 PG（Q3 修订，2026-12-08）**：`shop.UserEntity` 加 `tokensValidAfter` 列（cutoff）+ `TokenBlacklistEntity`/`TokenBlacklistRepository`（jti 级）+ `PgTokenBlacklist`（读时惰性忽略过期行 + `@Scheduled` 每小时清理）替换 `CaffeineTokenBlacklist`（连同其单测与 caffeine 依赖一并删除）；主类补 `@EnableScheduling` | `auth/filter/JwtAuthenticationFilter`、`auth/handler/RestAuthenticationEntryPoint`、`auth/handler/RestAccessDeniedHandler`、`auth/handler/AuthExceptionHandler`、`auth/AuthController`、`auth/controller/dto/*`、`auth/support/AuthErrorCode`、`auth/support/AuthApiException`、`auth/support/AuthErrorAttributes`、`auth/support/AuthErrorResponseWriter`、`auth/entity/TokenBlacklistEntity`、`auth/repository/TokenBlacklistRepository`、`auth/service/PgTokenBlacklist` | `mvn test` 全绿；8081 实例 + `bruno run auth --env Lab` 全链路（登录→访问→刷新→复用检测→登出→旧 token 全灭）；**重启 8081 实例后旧 AT/RT 仍 401**；完事停实例 | review → commit（太大可拆 4a 链路 / 4b 接口 / 4c 黑名单 PG 三个 commit） |
| **M5 全局权限与测试** | `/api/admin/dashboard` `@PreAuthorize("hasRole('ADMIN')")` 演示；`AuthContext` 工具类；异步取用户（`DelegatingSecurityContextAsyncTaskExecutor` 包装）；T1–T15 落齐 | `auth/support/AuthContext`、测试类 | T1–T15 全绿；Bruno auth 文件夹全绿；shop/jvm 行为不回退 | review → commit |

> **4d 读缓存（2026-12-09 追加，随 4c 一起评审）**：`CachedTokenBlacklist`（`@Primary`，Caffeine read-through + 写穿）替换注入点，TTL = `jwt.blacklist-cache-ttl`（默认 5s）；6 条单测（命中/过期回源/写穿/链撤销整清）；跨实例 ≤TTL 有界窗口记入 [jwt.md §3.3](jwt.md#33-黑名单三类记录pg-落库)。

---

## 12. 决策记录（已确认 · 2026-11-16）

| # | 决策点 | 结论 | 备注 |
|---|---|---|---|
| Q1 | JWT 库 | **jjwt 0.13.0** | 2026-12-07 修订（原 0.11.5）；0.12+ 新 API，生成/解析透明，适合教学仓库 |
| Q2 | 刷新策略 | **旋转 + 复用检测 + 链撤销** | PG 持久化黑名单支撑，完整方案 |
| Q3 | 登出黑名单 | **本期就做；存储 2026-12-08 修订：Caffeine 本地缓存 → PG 落库** | 动因：Caffeine 随重启丢失 = 登出/链撤销语义塌；黑名单只有单一消费方，不值得为它引 Redis；接口 `TokenBlacklistService` 不变，只换实现类。**备选已否**：users 表存单 RT（白名单式）——仅支持单会话（后登录踢前者）、登出后 AT 仍有 ≤30m 真空、刷新增写与业务同抢 users 行 |
| Q4 | 用户数据源 | **JPA + PostgreSQL（本期引入）** | 种子账号 admin/user；测试 H2 替身 |
| Q5 | 签名算法 | **HS256** | 密钥 ≥256bit，环境变量注入 |
| Q6 | 错误码风格 | 大写字符串枚举 | 按推荐执行 |
| Q7 | Refresh Token 传输 | **请求体 `{refreshToken}`**（2026-12-08 修订，原 `Refresh-Token` 自定义头） | 贴 OAuth2 主流（RFC 6749 §6 `refresh_token` 走 body）；字段缺失/空白 → 400 `VALIDATION_FAILED`，与 login `@NotBlank` 同口径 |
| Q8 | users 表落地时机 | **随业务骨架提前落地（2026-11-28），扩列 phone/id_card** | 脱敏切面素材；M1 直接复用，详见 shop.md |
| Q9 | 既有接口保护范围 | **业务全锁 + 排查现场白名单**（2026-12-07） | `anyRequest().authenticated()`；白名单仅 `/api/auth/login`、`/api/auth/refresh`、`/oom/**`、`/cpu/**`、`/aop/**`、`/actuator/health`；既有 shop 测试补 `@WithMockUser` |
| Q10 | 401/403 错误体 | **统一 `{code,message}`**（2026-12-07） | `code` 存大写错误码字符串；废弃旧五字段样例（`error`/`path`/`timestamp`/数字 code） |

> 推翻 Q1–Q10 任一决策时，在本表补记新决策与日期（备选方案：oauth2-resource-server、RS256，评审时已否决）。
