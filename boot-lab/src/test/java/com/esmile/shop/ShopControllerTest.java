package com.esmile.shop;

import com.esmile.shop.entity.ProductEntity;
import com.esmile.shop.repository.ProductRepository;
import com.esmile.shop.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.UUID;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * @Classname ShopControllerTest
 * @Description 业务端点冒烟：用户详情脱敏格式、商品列表、下单 200、参数校验 400
 * @Date 11/28/2026
 * @Created by nisran
 */
@WithMockUser
@AutoConfigureMockMvc
@SpringBootTest
class ShopControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ProductRepository productRepository;

    @Test
    void userDetail() throws Exception {
        Long id = userRepository.findByUsername("admin").orElseThrow().getId();

        mockMvc.perform(get("/api/users/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("admin"))
                .andExpect(jsonPath("$.phone").value("138****0001"))
                .andExpect(jsonPath("$.idCard").value("110101********1234"))
                .andExpect(jsonPath("$.roles[0]").value("ROLE_ADMIN"))
                .andExpect(jsonPath("$.points").value(greaterThanOrEqualTo(0)));
    }

    @Test
    void productListContainsSeeds() throws Exception {
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(greaterThanOrEqualTo(2)));
    }

    @Test
    void placeOrderOk() throws Exception {
        Long userId = userRepository.findByUsername("user").orElseThrow().getId();
        ProductEntity product = productRepository.save(new ProductEntity(
                "mvc-order-" + UUID.randomUUID(), new BigDecimal("5.50"), 10));

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":%d,\"productId\":%d,\"quantity\":2}".formatted(userId, product.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productName").value(product.getName()))
                .andExpect(jsonPath("$.status").value("CREATED"));
    }

    @Test
    void invalidOrderReturns400() throws Exception {
        Long userId = userRepository.findByUsername("user").orElseThrow().getId();
        ProductEntity product = productRepository.save(new ProductEntity(
                "mvc-invalid-" + UUID.randomUUID(), new BigDecimal("1.00"), 10));

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":%d,\"productId\":%d,\"quantity\":0}".formatted(userId, product.getId())))
                .andExpect(status().isBadRequest());
    }
}
