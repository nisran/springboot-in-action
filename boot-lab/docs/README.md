# boot-lab 模块 · 文档地图（docs as code）

> 本目录文档与代码**同库同源**：改了代码或行为，必须同步更新对应文档（同一个 PR 内）。
> 维护起点：2026-11-17

---

## 1. 文档地图

| 文档 | 类型 | 职责（各尽其职） | 什么时候读 |
|---|---|---|---|
| [jwt-auth-design.md](jwt-auth-design.md) | **PRD 总纲** | **Why 与范围**：背景目标、整体流程编排、7 项决策记录、里程碑、测试计划、API 契约 | 立项评审、全局回归、新人接手 |
| [jwt.md](jwt.md) | **JWT 专题** | **Token 层 How**：claims、签名密钥、签发/解析、TTL、旋转+复用检测、黑名单三类记录、实现约束 | 动 TokenService、调 TTL、换 JWT 库 |
| [spring-security.md](spring-security.md) | **Security 专题** | **认证授权层 How**：SecurityFilterChain 配置、JwtAuthenticationFilter、401/403 统一响应、方法级安全、全局取用户、实现约束 | 动安全链路、加接口、取当前用户 |
| [jpa.md](jpa.md) | **JPA 专题** | **数据层 How**：users/user_roles 模型、Repository、用户加载、种子数据、ddl-auto、H2 测试替身、实现约束 | 动用户表、角色模型、DB 配置 |
| [jpa-lab.md](jpa-lab.md) | **JPA 实验记录** | **08 章实现线**：按笔记 §02 逐块实现，每块 = 代码 + 测试 + 记录（独立 commit） | 查某教学块的实现与结论 |
| [shop.md](shop.md) | **Shop 专题** | **业务骨架 How**：products/orders 模型、下单主链路、API 契约、种子数据、实现约束 | 动业务实体、下单流程、shop 接口 |
| [redis.md](redis.md) | **Redis 专题** | **缓存层 How**：客户端选型、连接配置、Cache-Aside 编排、分布式锁（手工版）与实现约束 | 接 Redis、动缓存、加缓存场景、动分布式锁 |
| [announcement.md](announcement.md) | **公告专题** | **公告域 How**：表模型、API 契约、鉴权、种子 | 动公告接口、公告表 |
| [data-model.md](data-model.md) | **数据模型速查** | **七张表 ER 图与关键字段口径**：关系（物理/逻辑）、易错字段、建表约定 | 看表、加表、理表间关系 |
| [mvc.md](mvc.md) | **MVC 专题** | **请求级拦截器 How**：requestId、访问日志、注册顺序、边界与 MUST | 动拦截器、加请求上下文 |

## 2. 职责边界（防止同一内容两处维护）

1. **PRD 只回答 Why 与范围**——目标、决策及理由、流程编排、对外契约（API/错误码）、里程碑。不复制实现细节，细节一律链接专题。
2. **专题文档回答 How**——代码骨架、配置、行为规则与实现约束（MUST）。各管一层：jwt.md 管令牌，spring-security.md 管链路，jpa.md 管数据。
3. **交叉内容只归属一个文档**，其他文档引用不复制：
   - 黑名单**机制与三类记录** → 归 `jwt.md`（token 生命周期）；
   - Filter 中的黑名单**接入点**（怎么查、查到怎么办）→ 归 `spring-security.md`；
   - claims 里的 `roles` 字段定义 → 归 `jwt.md`；**roles 数据从哪来** → 归 `jpa.md`；
   - 错误码的**对外契约表** → 归 PRD；错误的**产生与转换逻辑** → 归 `spring-security.md`；
   - 全局**表结构与关系图** → 归 `data-model.md`；各表字段语义 → 归对应专题（jpa.md / shop.md / jwt.md）。
4. 新增内容不确定归属时：先查路由表，再问。

## 3. 同步路由表（改了什么 → 必须同步哪些文档）

| 改动 | jwt.md | spring-security.md | jpa.md | shop.md | PRD |
|---|:---:|:---:|:---:|:---:|:---:|
| claims 结构 / 签名算法 / 密钥策略 | ✅ | | | | API 响应若变 |
| TTL / 旋转 / 复用检测 / 黑名单策略 | ✅ | Filter 接入点说明 | | | 错误码若变 |
| 过滤器链 / 白名单 URL / 401·403 处理 | | ✅ | | | 异常场景表 |
| 全局取用户方式 / 方法级安全 | | ✅ | | | |
| 用户表结构 / 角色模型 / 种子账号 | roles 定义核对 | DetailsService 映射核对 | ✅ | | |
| 业务实体 / 下单流程 / shop 接口 | | | users 表相关核对 | ✅ | shop 接口契约变更记录 |
| 新增 / 修改接口 | | 鉴权注解核对 | | shop 接口则 ✅ | ✅ API 契约 |
| 测试用例增删 | | | | | ✅ 测试计划 |
| 换 Redis（未来） | 黑名单策略不变，换实现类 | 无需改 | | | ✅ 决策记录补记 |

> **MVC 拦截器线（2026-12-01 新增）**：requestId / 访问日志 / 注册顺序 / 路径排除变化 → [mvc.md](mvc.md)；涉及接口契约（幂等 header、409）时同时改 [shop.md](shop.md)。
> **Redis 缓存线（2026-12-18 新增）**：Redis 接入 / 连接配置 / 缓存编排变化 → [redis.md](redis.md)；涉及业务接口契约时同步对应业务文档（shop.md 等）。
> **公告域（2026-12-18 新增）**：公告表 / 接口 / 鉴权变化 → [announcement.md](announcement.md) + [data-model.md](data-model.md)；缓存编排变化 → [redis.md](redis.md)。
> **表结构变更（新表 / 新列 / 关系变化）** → 先改 JPA 实体（真源），再同步 [data-model.md](data-model.md) 的 ER 图与字段口径，以及对应专题。

## 4. 变更铁律

- **代码行为变了、文档没变 = bug**。这是 docs as code 的底线；
- 每个专题文档底部都有「改动同步提醒」小节，提交前对照自查；
- 文档改动与代码改动放**同一个 PR**，评审时一起看。
