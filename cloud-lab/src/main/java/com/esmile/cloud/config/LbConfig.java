package com.esmile.cloud.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/** @LoadBalanced 让 RestTemplate 把 URL 里的服务名交给 LoadBalancer 换成实例地址。 */
@Configuration
public class LbConfig {

    @Bean
    @LoadBalanced
    RestTemplate lbRestTemplate() {
        return new RestTemplate();
    }
}
