package com.esmile.shop.repository;

import com.esmile.shop.entity.ProductEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * @Description 商品仓库
 * @Date 11/28/2026
 * @Created by nisran
 */
public interface ProductRepository extends JpaRepository<ProductEntity, Long> {

    boolean existsByName(String name);   // 种子幂等判断用
}
