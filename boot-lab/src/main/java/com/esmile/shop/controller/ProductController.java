package com.esmile.shop.controller;

import com.esmile.shop.entity.ProductEntity;
import com.esmile.shop.exception.BizException;
import com.esmile.shop.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * @Description 商品资源接口
 * @Date 11/29/2026
 * @Created by nisran
 */
@RestController
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @GetMapping("/api/products")
    public List<ProductEntity> list() {
        return productService.list();
    }

    @GetMapping("/api/products/{id}")
    public ProductEntity get(@PathVariable Long id) {
        return productService.get(id);
    }

    @ExceptionHandler(BizException.class)
    public ResponseEntity<Map<String, String>> onBizException(BizException e) {
        return ResponseEntity.status(e.getStatus())
                .body(Map.of("code", e.getCode(), "message", e.getMessage()));
    }
}
