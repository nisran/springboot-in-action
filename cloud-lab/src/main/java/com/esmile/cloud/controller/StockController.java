package com.esmile.cloud.controller;

import com.esmile.cloud.dto.StockInfo;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/** 提供方端点：同一个 jar 起多份（8081/8082），充当 stock-service 的实例。 */
@RestController
public class StockController {

    private final int port;

    StockController(Environment env) {
        this.port = Integer.parseInt(env.getProperty("server.port", "8080"));
    }

    @GetMapping("/cloud/stock/info")
    public StockInfo info() {
        return new StockInfo("stock-service", port, Instant.now());
    }
}
