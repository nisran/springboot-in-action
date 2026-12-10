package com.esmile.web.advice;

import com.esmile.shop.entity.ProductEntity;
import com.esmile.shop.repository.ProductRepository;
import com.esmile.shop.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * @Classname GlobalExceptionHandlerTest
 * @Description 全局异常处理：业务异常状态码、校验 400、静态资源 404 不被吞、未知异常 500
 * @Date 12/01/2026
 * @Created by nisran
 */
@WithMockUser
@AutoConfigureMockMvc
@SpringBootTest
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ProductRepository productRepository;

    @Test
    void bizExceptionUsesItsStatusAndCode() throws Exception {
        mockMvc.perform(get("/api/users/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void validationFailureReturns400WithFieldMessage() throws Exception {
        Long userId = userRepository.findByUsername("user").orElseThrow().getId();
        ProductEntity product = productRepository.save(new ProductEntity(
                "advice-" + UUID.randomUUID(), new BigDecimal("1.00"), 10));

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":%d,\"productId\":%d,\"quantity\":0}".formatted(userId, product.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.message").value(containsString("quantity")));
    }

    @Test
    void staticResource404IsNotSwallowedInto500() throws Exception {
        mockMvc.perform(get("/no-such-resource"))
                .andExpect(status().isNotFound());
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{bad"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unsupportedMediaTypeReturns415() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("x"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void pathTypeMismatchReturns400() throws Exception {
        mockMvc.perform(get("/api/users/abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unexpectedExceptionMapsTo500() {
        ResponseEntity<Map<String, String>> response =
                new GlobalExceptionHandler().onUnexpected(new IllegalStateException("boom"));

        assertThat(response.getStatusCode().value()).isEqualTo(500);
        assertThat(response.getBody())
                .containsEntry("code", "INTERNAL_ERROR")
                .containsEntry("message", "系统繁忙");
    }
}
