package com.esmile.shop.controller;

import com.esmile.shop.entity.ProductEntity;
import com.esmile.shop.model.SeckillVO;
import com.esmile.shop.service.ProductService;
import com.esmile.shop.service.SeckillService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * @Description 商品资源接口
 * @Date 11/29/2026
 * @Created by nisran
 */
@RestController
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;
    private final SeckillService seckillService;

    @GetMapping("/api/products")
    public List<ProductEntity> list() {
        return productService.list();
    }

    @GetMapping("/api/products/{id}")
    public ProductEntity get(@PathVariable Long id) {
        return productService.get(id);
    }

    /** 秒杀演示场（redis.md §9）：分布式锁保护扣库存；delayMs 是教学旋钮，拖长临界区演示双持锁 */
    @PostMapping("/api/products/{id}/seckill")
    public SeckillVO seckill(@PathVariable Long id,
                             @RequestParam(defaultValue = "0") long delayMs) {
        return seckillService.seckill(id, delayMs);
    }
}
