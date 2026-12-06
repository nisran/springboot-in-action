package com.esmile.cloud;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/** Spring Cloud 教学演练场：实例列表走 SimpleDiscoveryClient 静态配置，不起真实注册中心。 */
@SpringBootApplication
@EnableFeignClients
public class CloudLabApplication {

    public static void main(String[] args) {
        SpringApplication.run(CloudLabApplication.class, args);
    }
}
