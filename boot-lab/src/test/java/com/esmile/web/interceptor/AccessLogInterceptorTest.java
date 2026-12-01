package com.esmile.web.interceptor;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @Classname AccessLogInterceptorTest
 * @Description 访问日志单元测试：一行包含 method/URI/status/耗时
 * @Date 12/01/2026
 * @Created by nisran
 */
@ExtendWith(OutputCaptureExtension.class)
class AccessLogInterceptorTest {

    private final AccessLogInterceptor interceptor = new AccessLogInterceptor();

    @Test
    void logsMethodUriStatusAndCost(CapturedOutput output) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/products");
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setStatus(200);

        interceptor.preHandle(request, response, new Object());
        interceptor.afterCompletion(request, response, new Object(), null);

        assertThat(output.toString()).contains("[API] GET /api/products -> 200 in");
    }

    @Test
    void marksUnhandledException(CapturedOutput output) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/orders");
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setStatus(500);

        interceptor.preHandle(request, response, new Object());
        interceptor.afterCompletion(request, response, new Object(), new IllegalStateException("boom"));

        assertThat(output.toString()).contains("ex=IllegalStateException");
    }
}
