package com.esmile.auth;

import com.esmile.auth.controller.dto.LoginRequest;
import com.esmile.auth.controller.dto.RefreshRequest;
import com.esmile.auth.controller.dto.TokenResponse;
import com.esmile.auth.controller.dto.UserInfo;
import com.esmile.auth.model.AccessClaims;
import com.esmile.auth.model.LoginUser;
import com.esmile.auth.service.AuthService;
import com.esmile.auth.support.AuthErrorAttributes;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证入口四接口（PRD §8）：只做 HTTP 映射，业务编排在 AuthService。
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request.username(), request.password());
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request.refreshToken());
    }

    @GetMapping("/me")
    public UserInfo me(@AuthenticationPrincipal LoginUser user) {
        return new UserInfo(user.userId(), user.username(),
                user.roles().stream().map(Enum::name).toList());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(
            @RequestAttribute(name = AuthErrorAttributes.ACCESS_CLAIMS, required = false)
            AccessClaims accessClaims,
            @Valid @RequestBody RefreshRequest request) {
        authService.logout(accessClaims, request.refreshToken());
    }
}
