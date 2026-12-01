# Boot 4 迁移配方：spring-batch / springboot-webflux

> 出处：原分支 `spring-boot-4.1.2` 的 commit `46ecbe2`（2026-11-16，SB 4.1.2 / Java 21）。分支已于 2026-12-01 删除，历史存于 tag `archive/4.1.2-java21`（`git show 46ecbe2`）。
> 用途：主仓这两个模块仍是旧基线（`spring-batch` 3.1.1/17/MySQL、`springboot-webflux` 3.4.3/17），升级时照抄下列改动；重做时 parent 换 4.1.3、Java 换 25，其余不变。
> 验证：`mvn -f spring-batch/pom.xml clean compile`、`mvn -f springboot-webflux/pom.xml clean test`。

## 1. spring-batch：3.1.1 → 4.x（Batch 6）

### 依赖

| 项 | 旧 | 新 |
|---|---|---|
| parent / java | 3.1.1 / 17 | 4.1.3 / 25 |
| JDBC | 无 | 显式 `spring-boot-starter-jdbc`（Boot 4 的 starter-batch 不再传递，否则没有 DataSource/事务管理器） |
| 驱动 | `mysql:mysql-connector-java` | `org.postgresql:postgresql`，`scope=runtime` |
| quartz | 有 | 删（示例未用到） |
| test | 无 scope | `scope=test` |

### 代码

| 位置 | 旧 | 新 |
|---|---|---|
| Job/Step 构建 | 注入 `JobBuilderFactory` / `StepBuilderFactory` | `new JobBuilder(name, jobRepository)`、`new StepBuilder(name, jobRepository).chunk(n, txManager)`；构造注入 `JobRepository` + `PlatformTransactionManager` |
| 启动注解 | `@EnableBatchProcessing` | 删除（保留会关掉 Boot 的 batch 自动配置） |
| 启动方式 | `getBean("jobLauncher")` + `JobLauncher.run` | `getBean(JobOperator.class).start(job, params)`，返回 `JobExecution`（Boot 4 不再暴露 `jobLauncher` bean） |
| 包名（core） | `batch.core.Job`、`core.Step`、`core.JobParameters*`、`core.launch.support.RunIdIncrementer` | `core.job.Job`、`core.step.Step`、`core.job.parameters.JobParameters/JobParametersBuilder/RunIdIncrementer`、`core.job.builder.JobBuilder`、`core.step.builder.StepBuilder`、`core.launch.JobOperator` |
| 异常 | `core.repository.*`、`core.JobParametersInvalidException` | `core.launch.JobExecutionAlreadyRunningException/JobInstanceAlreadyCompleteException/JobRestartException`、`core.job.parameters.InvalidJobParametersException` |
| Item 接口 | `org.springframework.batch.item.ItemReader/ItemProcessor/ItemWriter` | `org.springframework.batch.infrastructure.item.*` |
| ItemWriter | `write(List<? extends T>)` | `write(Chunk<? extends T>)`，取 `chunk.getItems()` |

### 配置（application.yml）

- datasource 换 PG：`jdbc:postgresql://localhost:5432/spring_boot_action`，驱动 `org.postgresql.Driver`（库需先手工 `CREATE DATABASE`）
- `spring.sql.init.schema-locations` → `classpath:/org/springframework/batch/core/schema-postgresql.sql`
- `spring.batch.jdbc.initialize-schema: always`；`spring.batch.job.enabled: false`（保持 main 方法手动触发，便于重复测试）
- 测试：原 `SpringBatchApplicationTests` 是整段注释的空壳，直接删

## 2. springboot-webflux：3.4.3 → 4.x

| 位置 | 旧 | 新 |
|---|---|---|
| parent / java | 3.4.3 / 17 | 4.1.3 / 25 |
| springdoc | `springdoc-openapi-starter-webflux-ui:2.3.0` | `3.2.0` |
| r2dbc-h2 | 固定 `1.0.0.RELEASE` | 去掉版本（BOM 管），`scope=runtime` |
| SecurityConfig 用户源 | `UserDetailsService` + `InMemoryUserDetailsManager` | `ReactiveUserDetailsService` + `MapReactiveUserDetailsService`（响应式认证只认这个） |
| SecurityConfig 过滤器链 | 无 `@Bean`、未显式启用 httpBasic | 加 `@Bean` + `httpBasic(withDefaults())`，否则自定义链不会注册 `BasicAuthenticationWebFilter` |
| application.yaml | `spring.r2dbc.*` 缩进错位 | 归位；URL 追加 `;CASE_INSENSITIVE_IDENTIFIERS=TRUE`（Framework 7 的 R2DBC 生成 SQL 给表名加引号，H2 默认转大写会不匹配） |
| 测试 | — | `FluxTest` / `UserRepositoryTest` 随 API 与标识符大小写适配 |

## 3. esmile-common（顺带）

- pom 补 XML 声明与 description，`source/target 17` → `maven.compiler.release`；本模块无 parent，release 值按使用方基线定（主仓其余模块仍 17）。

## 4. 没有迁移价值的部分

该 commit 还把 `spring-data-jpa` / `spring-security` 并进 `spring-boot`——这条路 main 已放弃：`1caa31d` 直接删了这两个模块，业务骨架在 `boot-lab/shop`、安全设计见 `boot-lab/docs/jwt-auth-design.md`。**不要参照。**
