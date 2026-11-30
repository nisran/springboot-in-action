# Spring & Spring Boot

结合简单代码了解spring核心功能

## Spring Boot Test

- 单元测试
- 继承测试

## Spring Boot Validator

常见的validator

- hibernate column validate

- spring notnull 注解：这应该是解释性注解，用于生成文档和idea

- 方法注解：springboot IO

- controller注解

    

引入：

```xml
```



## Spring Boot Actuator

document: [Production-ready Features (spring.io)](https://docs.spring.io/spring-boot/4.1/reference/actuator/index.html)

springboot 提供了很多production-ready 功能，帮你实现auditing，health，matrics等监督功能。这些功能一般通过HTTP终端或者JMX来提供，前者用的较多。

可以通过引入`spring-boot-starter-actuator`，其提供了所有的功能，无需developer实现。

### Enableing Endpoint

首先访问`localhost:8080/actuator`可以看到actuator开发的接口，如：`health，beans，info，mapping `等等。

- 默认情况都是开启的，出了shutdown
- 也可以关掉默认的配置，按需打开

### Exposing Endpoint

虽然endpoint是打开的但是没有暴露出去，出了health接口，所有需要按需暴露。
