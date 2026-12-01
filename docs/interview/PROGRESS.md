# 教学进度与 Pending（跨 AI 工具共享 · 随仓库走）

> 本文件是教学状态的权威载体（见仓库根 AGENTS.md §信息分层）。每完成一段更新一次；AI 工具进入会话先读这里。

## 编号口径

- 笔记在 `docs/interview/`（18 章目录 + README.html 总路由，仓库内自足；旧外部路径 `/Users/alan/coding/docs/interview` 已废弃勿用）。
- 章节引用："3-4" = `03-jvm/04-垃圾收集器.html`（章-文件两级），"0302" 同义；04 章 = `04-spring/`。
- Git 状态：01-java (58468f9)、02-concurrency (0c8a1f8)、03-jvm (7094d39) 已 commit+push；04–18 章未跟踪。

## 当前进度（2026-12-01）

- **当前章：04-spring**——04-01 IoC 与 Bean（三好处 / Aware / 生命周期六步 / 三级缓存）已讲完；**04-02 AOP 已完整落地（2026-11-29/30）**：
  - 实体链路：更名 boot-lab（30ac6b3）→ 规矩落库（dbfee7b）→ 业务骨架基线（06dd8af）→ 日志切面（0a05097）→ 慢调用监控+开关（f9720b0）→ 数据脱敏（9ee6680）→ 限流+429（3cf6bfe）→ 失效场景纯文档化（b48abec）；
  - 规格：`boot-lab/docs/aop.md`（四切面 + 洋葱序 + 失效场景§6 文档声明 + 开关§7 + 生产替代§5.1）；业务载体见 `shop.md`；
  - 约定：切面全部带 `@ConditionalOnProperty(app.aop.*.enabled)`；**rate-limit 默认关闭**（限流干扰连续调试），其余默认开；失效场景/代理指纹**不写演示端点**，只在文档声明（用户 2026-11-30 拍板），验证走 `/actuator/beans` 看 `$$SpringCGLIB$$0`。
- **04-05 SpringMVC · 拦截器块已落地（2026-12-01）**：`RequestIdInterceptor`（`X-Request-Id` 透传/生成 32hex、MDC `requestId`、响应头、afterCompletion 清理；`/error` 复用 request attribute）+ `AccessLogInterceptor`（order 10，`/**` 排除 `/actuator/**`、`/error`，一行 `[API] METHOD URI -> status in Nms`，控制台不落库）+ `WebMvcConfig`（order 0/10，20 留给幂等）；`logging.pattern.level` 带 `%X{requestId:-}`；测试 `RequestIdInterceptorTest`(3) + `AccessLogInterceptorTest`(2) + `RequestIdIntegrationTest`(2)；规格 `boot-lab/docs/mvc.md`；教学口径补在 05 章 §04.1（HTML 未跟踪）。**幂等顺延后续章节；`@Async` MDC 传播（TaskDecorator）后续补**。
- **04-05 统一异常处理已落地（2026-12-01）**：`com.esmile.web.advice.GlobalExceptionHandler`（`@RestControllerAdvice` 限定 shop 控制器）——BizException 按自带 status/code；校验失败 400 `VALIDATION_FAILED`；框架 4xx（坏 JSON/415/路径类型不匹配）保留原状态码、code=`INVALID_REQUEST`；未处理 `Exception` 500 `INTERNAL_ERROR`（只接 Exception 不接 Error，OOM 交给容器）；3 个 Controller 局部 `@ExceptionHandler` 已删；`ErrorCode` 增 `VALIDATION_FAILED`/`INVALID_REQUEST`/`INTERNAL_ERROR`；测试 `GlobalExceptionHandlerTest`(7)；`shop.md` §3/§6 同步。限定 shop 控制器是为不吞静态资源 404。
- **03-事务章 · 积分 Phase 2 已落地（2026-11-30）**：积分改为 `OrderPlacedEvent` + `@TransactionalEventListener(AFTER_COMMIT)` + `@Async`（线程池异步，日志线程 `task-N`）；启动类 `@EnableAsync`；回滚不触发、异步失败不回滚订单；`OrderPointsTest` 改异步等待（成功/回滚/幂等）。Phase 1 的账本与余额不变（`point_records` + `users.points`）。缓存 @Cacheable+Caffeine 仍随后。
- **JVM 排查线（03-jvm/07）已闭环**：黑匣子参数（-Xms256m -Xmx512m + HeapDumpOnOutOfMemoryError + gc.log 5×20M 轮转）→ jstat -gcutil → jmap -histo → jmap dump（473M）→ IDEA/MAT 实锤（88B controller retained 461MB，static LEAK）→ gc.log 三问判读（频率/箭头/成本）+ gc,ergo / gc,cpu / heap / metaspace 子标签 → GC 空转事故复盘（FGC≈170 次/秒烧 CPU；kill -TERM 无效、须 -9，因 shutdown hook 抢不到时间片）。
- **CPU 高死循环指纹已闭环**：ps -M 99% R 纯用户态 → jstack RUNNABLE 栈顶业务帧 → jstack 头部 cpu/elapsed≈99.5% 数学互证单核吃满；判据 = 三次快照停同一行（死循环）vs 行号跳但出不了同一方法（低效算法）；RUNNABLE≠一定烧 CPU。
- **概念课已讲**：无终端排查四层骨架（Actuator threaddump/heapdump/metrics = HTTP 版 jstack/jmap/jstat）、优雅重启（server.shutdown=graceful，尚未进 application.yml）、P99/黄金四指标、Arthas（概念 + thread -n 3 三步动线剧本，未实战）、jstat/jps 列名判读三板斧、jps grep esmile / pgrep 动线。

## 未完成的练习作业（用户端）

1. `jcmd <pid> VM.flags` + `jstat -gcutil <pid> 1000` **闲置基线**输出待贴（打泄漏接口前先存）。
2. `jmap -histo <pid> | head -15` 闲置基线第二份待贴。
3. 死循环 jstack ×3（隔 5s）行号对比未做（曾误用同一份快照重贴——判读指纹：cpu=/elapsed= 逐毫秒相同=同一份数据）。
4. `/cpu/slow` 第二指纹待跑（找 http-nio-8080-exec-N RUNNABLE，行号在 bubbleSort 里跳但出不了同一方法；期间抓 2-3 次 jstack 不 grep 线程名）。
5. MAT 安装待办（aarch64 dmg 已给直链；无签名需 `xattr -cr /Applications/MemoryAnalyzer.app`）。
6. Arthas 未装（约定 `~/tools/arthas/arthas-boot.jar`；演示剧本：/cpu/start 点火 → `thread -n 3` 看 cpu-burn-demo 排第一）。

## 笔记 pending 重构（用户未确认，勿主动动 HTML）

- 04-GC基础：GC Roots 五种→七种（+被同步锁持有的对象、JMXBean/JVMTI 回调；老年代→年轻代经卡表也作根）；Full GC 六种触发"原因 vs 事件"映射表 + 日志 cause 指纹行（Allocation Failure / Metadata GC Threshold / System.gc() / Diagnostic Command / GCLocker Initiated GC）。
- 03-jvm/02-类加载：补"双亲委派会不会很慢"追问；修正 `-Xverify:none`（JDK 13 起弃用）措辞。
- 03-jvm/03-对象与内存：Mark Word"复用为什么成立"推导层（三互斥关系 + 分代年龄 + 8B 单 CAS）。
- 02-concurrency/03：轻量级锁"Lock Record 为什么放栈上"三原因。
- 术语定性（已讲、未入文档）：Major GC = 非正式社区说法，G1 后已过时，面试建议说"老年代收集"或"Full GC"；G1 让类卸载搭并发 Remark 便车（元空间不足在 G1 下日志带 `(initial-mark)`）。
- 链路追踪（traceId / Micrometer Tracing）：**不自建 04a 页**（2026-11-30 定，tracing 不属 Boot 主题）。递进落点：06-SpringCloud（Feign traceId 透传扩一小节）→ 08-HLD/17 可观测性（设计层，待写）→ 18-devops/08（落地层）→ boot-lab 演示跟 Cloud/可观测性一起做。18-devops/08 与 18-devops/README 指向 08-HLD/17 处已标"待写"（2026-11-30）。

## 教学风格（对任何讲课的 AI 工具）

- 用户是学习者：底层概念（classpath、javac 参数、依赖托管、JVM 默认值）从基础讲起；IDE 配置写到点哪一格（VM options 藏在 Modify options 里）。
- 提问规律：① 会问英文单词本义——先讲词源再讲框架语义；② 质疑设计顺序（"属性注入是不是太早"）——给"往后挪会怎样"的反证论证；③ 用类比确认理解——顺着对比、给判断口诀。
- 会主动贴本机真实日志/截图——顺着他的数据讲最有效；讲概念配本机真实输出（dump、jar 内文件）举例。
- 事实基线：JDK 25 默认 GC = G1（`UseG1GC=true {ergonomic}`，ZGC 从来不是默认）；仓库根 target/ 与模块 target/ 同名不同物，讲产物位置先画目录树。

## 相关链接

- 实战代码规格：`boot-lab/docs/shop.md`、`boot-lab/docs/aop.md`、`boot-lab/docs/mvc.md`
- 工程规矩与环境：仓库根 `AGENTS.md`
