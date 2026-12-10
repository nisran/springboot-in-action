# AGENTS.md · 仓库级工作规矩（对 AI 与人都生效）

> **信息分层（2026-11-29 立）：重要信息一律落仓库文件——工程规矩进本文件、模块细节进 `boot-lab/docs/*`、教学进度进 `docs/interview/PROGRESS.md`。任何单一 agent 工具的私有 memory 不承载重要信息**（用户可能使用 codex / Claude Code / pi / zcode 等多个工具，只有仓库文件是所有工具的公共入口）。各工具 memory 只允许存指针。
> 改规矩 = 改本文件或对应模块文档（同一个 PR）。

## 协作方式

- **不确定必须问**：方案取舍、需求歧义先问用户，不得自行假设默认值推进（与全局 ~/.zcode/AGENTS.md 同款铁律）。
- **一次只做一个功能块**（2026-11-29 立）：完成一块停下等用户读/确认，再进下一块；不要一口气堆"骨架+切面+测试+集合+文档"。每块对应**一个独立 commit**——好读代码、好提交。文档同步跟着它所属的代码块走，不压轴堆一起。
- **少说废话**（2026-11-23 确认）：技术答疑默认"表格/条目 + 触发信号/指纹 + 一句排查"，删过渡句与修辞性总结；**不要反复主动提议修改 interview-notes 的 HTML**——用户自己决定何时补文档。
- **分析不越权**（2026-11-25 确认）：诊断类请求只产出分析+证据+修复选项；对用户名下的进程/现场做停止、清理等动作前必须先问（"问原因"≠"授权处置"）。
- **先方案后动手**：改代码类任务先给完整可执行方案（含验证命令），等用户明确选路径/说动手才改文件。

## 工程约定

- **RESTful 铁律**（2026-11-29 立，细则见 boot-lab/docs/shop.md §3.1）：业务接口一律资源复数名词、`/api/**` 前缀、一资源一 Controller；POST 创建返 201，资源不存在 404，参数/业务规则违规 400 带 `{code,message}`。JVM/AOP 教学演示端点（`/oom` `/cpu` `/aop/rate-limit`）属排查现场，不受此约束。
- **Service 接口化**：`service` 包放接口、`service.impl` 放 `*Impl`，`@Service` 打在实现上。
- **枚举独立包**：枚举放 `enums` 包，entity 包只放表映射。
- **注释简约**：Javadoc/行注释一两行说清职责与关键 why；不复述 AGENTS.md/文档已有的规矩，不写教程散文。
- **docs as code**：改代码必须同 PR 同步 `boot-lab/docs/README.md` §3 路由表命中的文档；代码变了文档没变 = bug。
- **模块基线**：main = SB 4.1.3 / Java 25（boot-lab 模块，原 spring-boot 模块 2026-11-28 更名，包 `com.esmile.*`）；worktree 分支 = SB 4.1.2 / Java 21（`~/.zcode/worktrees/18bb/`，未推送）；`java-se` 模块 Java 21+`--enable-preview`，**必须 JDK 21 编译**；无聚合 pom；数据库一律 PG。
- **JWT 方案权威**：`boot-lab/docs/jwt-auth-design.md`（已评审，M1–M5 待实施；jjwt 按 0.13.0 实施）。
- **教学进度**：见 `docs/interview/PROGRESS.md`（JVM/并发章已闭环，04-spring 进行中）。
- **HTML 交付物**（用户点名要 HTML 时）：好看、生动、自包含（无 CDN）、多图表；不强求与笔记模板同款。boot-lab/docs 维持 md-only，不回退 HTML。

## 环境基线（macOS arm64）

- **JDK/Maven 归 SDKMAN**：default java = 25.0.5.1-tem；maven 3.9.14 与 3.10.2 双装、default = 3.10.2（用户未最终定夺）；`/Library/Java/JavaVirtualMachines` 为空，`/usr/libexec/java_home` 找不到 runtime 属正常。
- **Bash 工具 shell 不加载 SDKMAN init**：AI 工具内跑构建用绝对路径 `~/.sdkman/candidates/maven/current/bin/mvn`。
- **PG**：brew postgresql@18（superuser alan）；boot-lab 库 `springboot_in_action`（jpa.md §5 默认，2026-11-28 建，postgres/postgres）；旧约定 `spring_boot_action` 仍被其他模块引用。测试一律 H2 替身（jpa.md §6），不碰真实库。
- **IDEA 待办**：Project SDK 缺 25 待补（指 `~/.sdkman/candidates/java/25.0.5.1+2-tem`，SDKMAN 目录无 Contents/Home 层）；1.8 重复登记待清理。
- **macOS 诊断指纹**：`top -Hp` 是 Linux 语法不可用 → 用 `ps -M <pid>`；macOS jstack 的 nid=十进制 OS 线程号（与方括号内同值），直接 grep 线程名，无需 `printf %x`；`jmap -heap` JDK 9 已删，用 `jcmd GC.heap_info`。

## 踩坑记录

- **Boot 4 无 starter-aop**：`org.aspectj:aspectjweaver` 直接依赖，scope 必须 compile（runtime 会把 AspectJ API 挡在编译类路径外）；AopAutoConfiguration 仍在 spring-boot-autoconfigure。
- **Boot 4 升级史坑**（原 agent.md 内容救回）：Security 7 的 pattern 必须 `/` 开头；Batch 6 包名大挪移 + JobOperator；starter-batch 不带 jdbc；R2DBC 表名要加引号；MockMvc 测试注解换新包（`org.springframework.boot.webmvc.test.autoconfigure`）；Jackson 3 包名 `tools.jackson`；JDK 23+ 编译需 `<proc>full</proc>`（否则 lombok 全项目"找不到符号"）。
- **Boot 4 安全测试独立 starter**：`@WithMockUser` + MockMvc 的安全上下文自动配置不再随 `starter-test`，必须单独加 `spring-boot-starter-security-test`（test scope）；只加裸 `spring-security-test` 会 401。
- **Security 7 异步包装类挪包**：`DelegatingSecurityContextAsyncTaskExecutor` 从 `org.springframework.security.concurrent` 搬到 `org.springframework.security.task`（同批 `DelegatingSecurityContextTaskExecutor` 等），旧 import 编译不过。
- **自定义任意 Executor bean → Boot 默认 `applicationTaskExecutor` 退避**（`@ConditionalOnMissingBean(Executor.class)`）：裸 `@Async` 解析降级——多 bean 歧义 + 无 `taskExecutor` 名 → 兜底 `SimpleAsyncTaskExecutor`（每任务新线程，无池化）。实证：M5 加 `eventExecutor` 后积分监听线程从 `task-N` 变 `cTaskExecutor-N`。裸 `@Async` 一律点名执行器（如 `@Async("pointsExecutor")`）。
- **测试 yml 整体覆盖主配置**：`src/test/resources/application.yml` 与主配置同名时测试类路径优先、**整份替换**（不是合并），主 yml 的 `jwt:` 等自定义段必须在测试 yml 再写一遍。
- **搬包/删类后必须 `mvn clean`**：增量编译不删源码已搬走的孤儿 .class，会报 ConflictingBeanDefinitionException 全测试挂；IDEA 对应动作是 Rebuild Project。
- **Bruno**：只能在集合根（`boot-lab/bruno`）跑、且按文件夹跑（`run shop --env Local`）——**绝不能跑全集合**，`jvm/` 的 OOM 请求会把应用打到挂住；`res.getBody()` 对 JSON 返回**已解析对象**，断言按字段取；测试块名是 `tests` 不是 `test`（写错→解析失败只显示 File Info）；新增端点同步加 .bru，别另起 curl/Postman。**JWT 上线后**：先跑 `auth/1-登录`（脚本把双 token 存进环境变量），再跑 shop/actuator；这两个文件夹的请求已引用 `{{accessToken}}`。
- **OOM 纪律**：`/oom/heap` 绝不能进自动化测试或全集合跑（会把 JVM 打到 OOM）；练习实例建议挂 `-XX:+ExitOnOutOfMemoryError`。
