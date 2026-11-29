package com.esmile.shop.controller;

import com.esmile.shop.exception.BizException;
import com.esmile.shop.model.OrderRequest;
import com.esmile.shop.model.OrderVO;
import com.esmile.shop.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * @Description 订单资源接口
 * @Date 11/29/2026
 * @Created by nisran
 */
@RestController
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping("/api/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderVO create(@Valid @RequestBody OrderRequest request) {
        return orderService.placeOrder(request.userId(), request.productId(), request.quantity());
    }

    @ExceptionHandler(BizException.class)
    public ResponseEntity<Map<String, String>> onBizException(BizException e) {
        return ResponseEntity.status(e.getStatus())
                .body(Map.of("code", e.getCode(), "message", e.getMessage()));
    }
}
