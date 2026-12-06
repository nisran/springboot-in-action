package com.esmile.cloud.controller;

import com.esmile.cloud.client.StockClient;
import com.esmile.cloud.dto.StockInfo;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 消费方端点：Feign 自动集成 LB 与 RestTemplate 手动 @LoadBalanced 两条路径对照。 */
@RestController
public class ConsumerController {

    private final StockClient stockClient;
    private final RestTemplate lbRestTemplate;

    ConsumerController(StockClient stockClient, RestTemplate lbRestTemplate) {
        this.stockClient = stockClient;
        this.lbRestTemplate = lbRestTemplate;
    }

    @GetMapping("/cloud/feign/call")
    public StockInfo viaFeign() {
        return stockClient.info();
    }

    @GetMapping("/cloud/lb/rest")
    public StockInfo viaRest() {
        return lbRestTemplate.getForObject("http://stock-service/cloud/stock/info", StockInfo.class);
    }
}
