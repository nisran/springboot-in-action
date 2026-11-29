package com.esmile.shop.service.impl;

import com.esmile.shop.entity.ProductEntity;
import com.esmile.shop.enums.ErrorCode;
import com.esmile.shop.exception.BizException;
import com.esmile.shop.repository.ProductRepository;
import com.esmile.shop.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * @Description 商品服务实现
 * @Date 11/29/2026
 * @Created by nisran
 */
@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;

    @Override
    public List<ProductEntity> list() {
        return productRepository.findAll();
    }

    @Override
    public ProductEntity get(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.PRODUCT_NOT_FOUND, "商品不存在: id=" + id, HttpStatus.NOT_FOUND));
    }
}
