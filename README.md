# springboot-in-action

Spring / Spring Boot 学习实战仓库：可运行的 demo + 成体系的面试笔记。

## 模块

| 模块 | 内容 | 技术栈 |
|---|---|---|
| [boot-lab](boot-lab/) | 主演练场：shop 业务骨架、AOP 四切面、事务与事件、JVM 排查 demo、MVC 拦截器、统一异常 | Spring Boot 4.1.3 / Java 25 |
| [springboot-webflux](springboot-webflux/) | 响应式 WebFlux 入门 | Spring Boot 3.4.3 / Java 17 |
| [spring-batch](spring-batch/) | Spring Batch 批处理 | Spring Boot 3.1.1 / Java 17 |
| [java-se](java-se/) | Java 标准库练习（如 LRU Cache 设计） | Java 21 + `--enable-preview` |
| [esmile-common](esmile-common/) | 公共枚举等基础类 | Java 17 |
| [docs/interview](docs/interview/) | 面试知识地图：18 章 HTML 笔记 + 进度 | — |

没有聚合 pom，各模块独立构建。

## 环境要求

- JDK 25（boot-lab）、JDK 21（java-se，必须 JDK 21 编译）、其余模块 JDK 17
- Maven 3.10+
- PostgreSQL 18：仅 boot-lab 运行期需要，库 `springboot_in_action`（默认 `postgres/postgres`，可用 `PG_HOST` / `PG_DB` / `PG_USER` / `PG_PASSWORD` 覆盖）；测试一律 H2，不碰真实库

## 快速开始

```bash
# 起 boot-lab（默认 8080，需本地 PG）
mvn -f boot-lab/pom.xml spring-boot:run

# 跑测试（H2 替身）
mvn -f boot-lab/pom.xml test
```

接口用例在 [boot-lab/bruno](boot-lab/bruno)，用 Bruno **按文件夹**运行（如 `run shop --env Local`），不要跑整个集合（`jvm/` 的 OOM 请求会打挂应用）。

## 文档

- 仓库规矩与工程约定：[AGENTS.md](AGENTS.md)
- boot-lab 模块规格与文档地图：[boot-lab/docs/README.md](boot-lab/docs/README.md)（JWT、Security、JPA、Shop、MVC、AOP 各专题）
- Boot 4 迁移配方（spring-batch / springboot-webflux）：[docs/boot4-migration.md](docs/boot4-migration.md)
- 教学进度与待办：[docs/interview/PROGRESS.md](docs/interview/PROGRESS.md)
- 面试笔记总目录：[docs/interview/README.html](docs/interview/README.html)
