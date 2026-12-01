package com.esmile.web.interceptor;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @Classname RequestIdInterceptorTest
 * @Description requestId 单元测试：透传、生成、非法替换、MDC 清理
 * @Date 12/01/2026
 * @Created by nisran
 */
class RequestIdInterceptorTest {

    private final RequestIdInterceptor interceptor = new RequestIdInterceptor();

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void echoesValidHeaderAndClearsMdc() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(RequestIdInterceptor.HEADER, "demo-123");
        MockHttpServletResponse response = new MockHttpServletResponse();

        interceptor.preHandle(request, response, new Object());

        assertThat(response.getHeader(RequestIdInterceptor.HEADER)).isEqualTo("demo-123");
        assertThat(MDC.get(RequestIdInterceptor.MDC_KEY)).isEqualTo("demo-123");

        interceptor.afterCompletion(request, response, new Object(), null);
        assertThat(MDC.get(RequestIdInterceptor.MDC_KEY)).isNull();
    }

    @Test
    void generates32HexWhenHeaderMissing() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        interceptor.preHandle(new MockHttpServletRequest(), response, new Object());

        assertThat(response.getHeader(RequestIdInterceptor.HEADER)).matches("[0-9a-f]{32}");
    }

    @Test
    void regeneratesWhenHeaderInvalid() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(RequestIdInterceptor.HEADER, "bad id!");
        MockHttpServletResponse response = new MockHttpServletResponse();

        interceptor.preHandle(request, response, new Object());

        assertThat(response.getHeader(RequestIdInterceptor.HEADER))
                .isNotEqualTo("bad id!")
                .matches("[0-9a-f]{32}");
    }
}
