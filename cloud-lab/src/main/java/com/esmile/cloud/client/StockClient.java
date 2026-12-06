package com.esmile.cloud.client;

import com.esmile.cloud.dto.StockInfo;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

/** 声明式调用 stock-service；LoadBalancer 从静态实例表挑一个，无需手动配地址。 */
@FeignClient(name = "stock-service")
public interface StockClient {

    @GetMapping("/cloud/stock/info")
    StockInfo info();
}
