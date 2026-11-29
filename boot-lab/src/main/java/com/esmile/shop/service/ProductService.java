package com.esmile.shop.service;

import com.esmile.shop.entity.ProductEntity;

import java.util.List;

/**
 * @Description 商品服务接口（实现见 service.impl）
 * @Date 11/29/2026
 * @Created by nisran
 */
public interface ProductService {

    List<ProductEntity> list();

    ProductEntity get(Long id);
}
