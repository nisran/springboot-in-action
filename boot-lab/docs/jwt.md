# JWT 专题：令牌设计、签发与生命周期

> 归属：`boot-lab/docs` · 类型：实现规格 · 更新：2026-12-18 · v2.4（读缓存已知问题拍板记录）
> 上游：[PRD 总纲](jwt-auth-design.md) · 文档地图：[README.md](README.md)
> **本文职责**：Token 层 —— claims、签名密钥、签发/解析、TTL、旋转+复用检测、黑名单三类记录、实现约束。
> Filter 如何消费 token → [spring-security.md](spring-security.md)；roles 数据从哪来 → [jpa.md](jpa.md)。

---

## 1. Token 设计

### 1.1 双令牌模型

| | Access Token | Refresh Token |
|---|---|---|
| 用途 | 访问业务接口 | 仅换新令牌，**不能**访问业务接口 |
| 有效期 | 30 分钟 | 7 天 |
| 传输 | `Authorization: Bearer <accessToken>` | 请求体 `{ "refreshToken": "…" }`（仅 refresh / logout 使用） |
| 携带 roles | ✅（签发时刻快照） | ❌（刷新时从数据库重载最新角色） |

安全模型：Access 高频传输、泄露窗口大 → 短有效期对冲；Refresh 低频使用 → 单次使用 + 复用检测 + 链撤销兜底（§3）。

Refresh 走**请求体**而非 `Authorization`：物理隔离两类凭证，误把 RT 带进业务接口会被 `token_type` 校验直接拦截；也是 OAuth2 主流做法（RFC 6749 §6 的 `refresh_token` 即走 body，Q7 2026-12-08 修订）。body 缺失/空白 → 400 `VALIDATION_FAILED`（与 login `@NotBlank` 同口径）。登录在**响应体**下发两个 token（不走响应头，避免被响应头日志收集）。

### 1.2 Claims 定义

| Claim | Access | Refresh | 用途 |
|---|:---:|:---:|---|
| `iss` | ✓ | ✓ | 签发方标识，解析时校验，防跨系统 token 串用 |
| `sub` | ✓ | ✓ | userId，刷新时据此重查数据库 |
| `username` | ✓ | ✓ | 仅日志排查友好，**不参与鉴权** |
| `roles` | ✓ | ✗ | Access 自带权限 → Filter 免查库；Refresh 不带 → 刷新拿最新角色 |
| `token_type` | `access` | `refresh` | **验签后必须强校验**（两类 token 同一密钥签出，不校验即互通） |
| `jti` | ✓ | ✓ | UUID。黑名单主键 + 复用检测主键 + 日志追踪 |
| `iat` / `exp` | ✓ | ✓ | 签发/过期时间（秒级 epoch）。链撤销用 `iat` 比较 cutoff |

生效语义：用户改角色/禁用 → 最迟下次刷新生效；登出/盗用 → 黑名单即时生效（§3）。

### 1.3 签出的 token 长什么样

```jsonc
// Header
{ "alg": "HS256", "typ": "JWT" }

// Payload（Access）
{
  "iss": "springboot-in-action",
  "sub": "1002",
  "username": "admin",
  "roles": ["ROLE_ADMIN"],
  "token_type": "access",
  "jti": "3f2a9c1e-8b4d-4e6a-9c2f-7d1b0a5e8f93",
  "iat": 1763270400,
  "exp": 1763272200          // iat + 1800s
}
// Refresh 差异：无 roles、token_type=refresh、exp = iat + 7d
```

---

## 2. 签发与解析（TokenService）

**分层铁律**：`TokenService` 是全模块**唯一直接使用 jjwt API 的类**，其他类面向自建模型（`AccessClaims` / `LoginUser`）。换 JWT 库只改这一个类。

### 2.1 依赖

```xml
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-api</artifactId>
    <version>0.13.0</version>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-impl</artifactId>
    <version>0.13.0</version>
    <scope>runtime</scope>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-jackson</artifactId>
    <version>0.13.0</version>
    <scope>runtime</scope>
</dependency>
```

> 0.13.0 是当前最新且最后一个 Java 7 分支；`jjwt-jackson` 内部走 Jackson 2（`com.fasterxml`），与 Boot 4 的 Jackson 3（`tools.jackson`）并存不冲突。

### 2.2 密钥管理

```java
// JwtProperties 绑定阶段 fail-fast 校验：解码后不足 32 字节（256bit）拒绝启动
SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
```

- HS256 要求密钥 ≥ 32 字节（短密钥 jjwt 抛 `WeakKeyException`），绑定阶段主动校验并给出清晰报错；
- 密钥经 `jwt.secret: ${JWT_SECRET:...}` 环境变量注入，真实密钥永不进 Git。

### 2.3 签发骨架

```java
public String generateAccessToken(LoginUser user) {
    Instant now = Instant.now();
    return Jwts.builder()
            .issuer(jwtProps.getIssuer())
            .subject(user.getUserId())
            .claim("username", user.getUsername())
            .claim("roles", user.getRoles())
            .claim("token_type", "access")
            .id(UUID.randomUUID().toString())             // jti
            .issuedAt(Date.from(now))                     // 0.13 仍收 java.util.Date
            .expiration(Date.from(now.plus(jwtProps.getAccessTokenTtl())))
            .signWith(key, Jwts.SIG.HS256)                // 显式算法（0.12+ 算法注册表）
            .compact();
}
// generateRefreshToken：去掉 roles，token_type=refresh，TTL 换 refresh-token-ttl
```

### 2.4 解析骨架与异常映射

```java
public AccessClaims parseAccessToken(String token) {
    Claims claims = Jwts.parser()
            .verifyWith(key)                             // 验签密钥（SecretKey，锁死 HMAC 家族）
            .requireIssuer(jwtProps.getIssuer())         // iss 校验
            .clockSkewSeconds(60)                        // 时钟容差
            .build()
            .parseSignedClaims(token)                    // ← 0.12+：会验签（替代 parseClaimsJws）
            .getPayload();
    if (!"access".equals(claims.get("token_type", String.class))) {
        throw new IncorrectClaimException(...);          // token_type 强校验
    }
    return AccessClaims.from(claims);
}
```

| 异常 | 含义 | 错误码（契约见 [PRD §5](jwt-auth-design.md#5-异常场景契约)） |
|---|---|---|
| `io.jsonwebtoken.security.SignatureException` | 签名不符（篡改/密钥不对） | `TOKEN_INVALID` |
| `ExpiredJwtException` | 过期 | `TOKEN_EXPIRED` |
| `MalformedJwtException` | 格式坏（非三段/编码错） | `TOKEN_INVALID` |
| `IncorrectClaimException` | iss / token_type 不符 | `TOKEN_TYPE_MISMATCH` / `TOKEN_INVALID` |
| `IllegalArgumentException` | token 为 null/空串 | `TOKEN_INVALID` |

> `TokenService` **原样抛出** jjwt 异常，不依赖 Web 层；错误码由 Filter（业务访问路径）与 AuthController（刷新/登出路径）按上表映射——落点见 [spring-security.md §4](spring-security.md#4-jwtauthenticationfilter)。

---

## 3. 生命周期：刷新、撤销与黑名单

### 3.1 有效期矩阵

| 参数 | 值 | 配置项 |
|---|---|---|
| Access TTL | 30m | `jwt.access-token-ttl` |
| Refresh TTL | 7d | `jwt.refresh-token-ttl` |
| 时钟容差 | 60s | `setAllowedClockSkewSeconds`（防多机时钟偏移引发随机 401 抖动） |

### 3.2 旋转与复用检测

- **旋转**：每次刷新同时签发新 AT + 新 RT（TTL 重置完整 7 天）——RT 单次使用，价值随使用即刻转移给下一代；
- **复用检测**：正常客户端只保存最新一代；**旧 RT 再现 = 盗用信号**（备份/泄露/中间人才会让旧 token 复活）；
- **链撤销**：检测到复用时登记用户级截止时刻 `userCutoff[userId] = now`，此后该用户所有 `iat < now` 的 token 一律拒绝（Filter 每请求查 `revokedBefore`；**刷新链路同样拦截**——签发于 cutoff 之前的 RT 再刷新直接拒绝，否则旧 RT 刷新一次即换出 `iat > cutoff` 的全新令牌对，整链撤销被绕过）——攻击者与正常用户手里的 token 全部作废，强制重新登录。宁错杀一次登录，不放过一条被盗链。

### 3.3 黑名单三类记录（PG 落库）

| 记录 | 存储 | 生命周期 | 谁写入 | 谁查询 |
|---|---|---|---|---|
| ① 登出吊销 | `token_blacklist` 行（id = `jti#REVOKED`） | `expires_at` = token 过期时刻 | logout | Filter 每请求 |
| ② 已用 RT | `token_blacklist` 行（id = `jti#USED_REFRESH`） | 同上 | refresh（首次使用） | refresh（复用检测） |
| ③ 用户级链撤销 | `users.tokens_valid_after` 列 | 永久（token 纪元） | refresh（检测到复用） | Filter 每请求 + refresh（cutoff 拦截） |

- **为什么落 PG（Q3，2026-12-08 修订）**：Caffeine 是 JVM 内存态，重启即丢——已登出的 RT 会复活最长 7 天，登出与链撤销语义整个塌掉；黑名单只有单一消费方，不值得为此引入 Redis。PG 已在跑，重启不丢、多实例天然共享；
- **主键 = `jti + "#" + kind`**：logout 时同一个 RT 要同时写 ① 与 ② 两行，只用 jti 做主键会冲突；
- **过期语义 = 读时惰性忽略 + 定时清理**：`existsByIdAndExpiresAtAfter(id, now)` 保证过期行视为不存在（`exp` 已能拦截），`@Scheduled` 每小时 `deleteByExpiresAtBefore(now)` 物理删除防表膨胀——正确性不依赖清理任务；
- **`userCutoff` 从 8 天 TTL 改为持久列**：cutoff 是用户属性（「token 纪元」），每用户一行、语义永久；旧 Caffeine 版 8 天过期只是内存实现的近似（保护对象最长是 7d 的 RT）；
- **接口化**：`TokenBlacklistService` 接口 + `PgTokenBlacklist` 实现 + `CachedTokenBlacklist` 装饰器；Filter/AuthService 零改动。
- **读缓存（2026-12-09 加）**：`CachedTokenBlacklist`（`@Primary`）垫在 PG 前做 Caffeine read-through，TTL = `jwt.blacklist-cache-ttl`（默认 5s）。**写穿**：本实例登出/复用登记即时生效；链撤销触发整清 cutoff 缓存。**跨实例已知窗口：≤TTL 内可能放行刚被吊销的 token**（有界不一致，接受该代价换读性能）；缓存只是加速层，清空/重启不影响任何正确性——真相永远在 PG。
- **已知问题、拍板不修（2026-12-18）**：put 与 `invalidateAll` 只生效于本实例，其他实例缓存里的旧值要等 TTL 才回源。窗口内后果：① 刚被吊销/标记已用的 token 可能被放行；② RT 复用检测可被绕过——受害者在 A 实例登记后，同一 RT 在 B 实例 ≤TTL 内 refresh 仍成功，盗用链撤销不触发；③ 链撤销后其他实例 ≤TTL 内仍可能放行 cutoff 之前的 token。**拍板：接受该有界窗口，不修改**；备选（缩短 TTL / 安全读路径 bypass / 换共享 Redis 删缓存）均未采用。

### 3.4 登出调用链

1. 客户端携 `Authorization`（AT）头 + 请求体 `{refreshToken}` 调 `POST /api/auth/logout`；
2. `revoke(AT.jti, AT.exp)` + `revoke(RT.jti, RT.exp)` + `markRefreshUsed(RT.jti, RT.exp)`；
3. 返回 204，客户端删本地存储；
4. 效果：旧 AT → Filter 命中黑名单 → `401 TOKEN_REVOKED`；旧 RT → refresh 查已用表 → `401 REFRESH_INVALID`。**登出即刻生效**。

### 3.5 时序总览

```
签发 ──▶ 使用 ──▶ 刷新(旋转+登记已用) ──▶ 再使用新对 ──▶ …
  │                                                    │
  ├── 登出 ──▶ jti 入黑名单 ──▶ Filter 拒绝(TOKEN_REVOKED)
  ├── RT 复用 ──▶ 链撤销 ──▶ 全家拒绝(TOKEN_REVOKED / REFRESH_REUSE_DETECTED)
  └── 自然过期 ──▶ exp 拦截 ──▶ 黑名单行读时忽略、定时清理物理删除
```

---

## 4. 实现约束（MUST）

1. claims 只放鉴权必需、可容忍过期的字段（userId / username / roles / token_type / jti / iat / exp）；JWT 不加密（Base64 即可读），绝不放手机号/邮箱/密码哈希等敏感信息；
2. 解析必须用 `parseSignedClaims()`（0.12+ 替代 `parseClaimsJws`，会验签）；未验签的 `parseUnsecuredClaims()`/`parse()` 禁止用于鉴权路径；
3. 防算法混淆靠 0.13 的 `verifyWith(SecretKey)`：只接受 HMAC 家族签名，`alg:none` 与 RSA/EC 令牌直接被拒；签发侧固定 `Jwts.SIG.HS256`，不读 token 自带 `alg`；
4. 验签后必须强校验 `token_type`——两类 token 同一密钥签出，不校验即互通；
5. exp 单位：claims 里是秒级 epoch，jjwt `expiration(Date)`/`issuedAt(Date)` 收毫秒——手工构造测试 token 时别搞混；
6. 时钟容差 `clockSkewSeconds=60`；
7. claims 不塞大对象（token 每请求随 Header 传输，体积即带宽）；
8. 手写解码 JWT 必须用 Base64Url decoder（`+/=` 已被替换为 `-_`）；
9. 黑名单条目按 token 自然过期时刻惰性失效：读时过滤 `expires_at`，清理任务只防表膨胀（不靠统一 TTL，也不让正确性依赖定时任务）；
10. 登出即失效（服务端最小必要状态）是既定决策，优先于无状态洁癖。

---

## 5. 改动同步提醒

改了本文覆盖的内容，按 [README 路由表](README.md#3-同步路由表改了什么--必须同步哪些文档) 同步：

- claims 结构 / TTL / 错误码 → **PRD**（API 契约、异常场景表）
- 黑名单在 Filter 中的调用方式变化 → **spring-security.md** §4
- roles 字段来源（用户表/角色模型）→ **jpa.md**
- 推翻 Q1–Q7 任一决策 → **PRD 决策记录**补记
