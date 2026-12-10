package com.esmile.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * @Classname RequestIdIntegrationTest
 * @Description 拦截器注册冒烟：响应头生成/透传
 * @Date 12/01/2026
 * @Created by nisran
 */
@WithMockUser
@AutoConfigureMockMvc
@SpringBootTest
class RequestIdIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void generatesHeaderWhenMissing() throws Exception {
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Request-Id"));
    }

    @Test
    void echoesIncomingHeader() throws Exception {
        mockMvc.perform(get("/api/products").header("X-Request-Id", "demo-123"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Request-Id", "demo-123"));
    }
}
