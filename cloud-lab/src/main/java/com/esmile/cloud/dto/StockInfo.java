package com.esmile.cloud.dto;

import java.time.Instant;

/** port 用来肉眼验证轮询是否换实例。 */
public record StockInfo(String service, int port, Instant time) {}
