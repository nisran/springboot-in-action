package com.esmile.auth.handler;

import com.esmile.auth.support.AuthErrorAttributes;
import com.esmile.auth.support.AuthErrorCode;
import com.esmile.auth.support.AuthErrorResponseWriter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/**
 * 未认证出口：读取 Filter 塞的细分码，缺省 UNAUTHORIZED。
 */
@Component
@RequiredArgsConstructor
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final AuthErrorResponseWriter writer;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        Object attr = request.getAttribute(AuthErrorAttributes.ERROR_CODE);
        AuthErrorCode code = attr instanceof AuthErrorCode c ? c : AuthErrorCode.UNAUTHORIZED;
        writer.write(response, HttpStatus.UNAUTHORIZED, code);
    }
}
