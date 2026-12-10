package com.esmile.auth.service;

import com.esmile.auth.config.JwtProperties;
import com.esmile.auth.controller.dto.TokenResponse;
import com.esmile.auth.model.AccessClaims;
import com.esmile.auth.model.LoginUser;
import com.esmile.auth.support.AuthApiException;
import com.esmile.auth.support.AuthErrorCode;
import com.esmile.auth.user.DatabaseUserDetailsService;
import io.jsonwebtoken.JwtException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * 认证编排层：登录/刷新/登出的业务规则都收在这里（Controller 只做 HTTP 映射）。
 * token 怎么签怎么验 → TokenService；黑名单三类记录 → TokenBlacklistService。
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final TokenService tokenService;
    private final TokenBlacklistService blacklist;
    private final DatabaseUserDetailsService userDetailsService;
    private final JwtProperties props;

    public TokenResponse login(String username, String password) {
        try {
            Authentication auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, password));
            return issueTokens((LoginUser) auth.getPrincipal());
        } catch (BadCredentialsException e) {
            throw new AuthApiException(HttpStatus.UNAUTHORIZED, AuthErrorCode.BAD_CREDENTIALS);
        } catch (DisabledException e) {
            throw new AuthApiException(HttpStatus.UNAUTHORIZED, AuthErrorCode.USER_DISABLED);
        }
    }

    public TokenResponse refresh(String refreshToken) {
        AccessClaims claims = parseRefreshToken(refreshToken);
        if (blacklist.isRevoked(claims.jti())) {            // 登出过的 RT：契约是 REFRESH_INVALID
            throw new AuthApiException(HttpStatus.UNAUTHORIZED, AuthErrorCode.REFRESH_INVALID);
        }
        if (blacklist.isRefreshUsed(claims.jti())) {
            // 盗用信号：整条链撤销。JWT iat 是秒级，cutoff 同样截到秒，
            // 否则撤销后同一秒内的新登录会被误杀（iat < 纳秒 cutoff）。
            blacklist.revokeUserFrom(claims.userId(),
                    Instant.now().truncatedTo(ChronoUnit.SECONDS));
            throw new AuthApiException(HttpStatus.UNAUTHORIZED, AuthErrorCode.REFRESH_REUSE_DETECTED);
        }
        if (blacklist.revokedBefore(claims.userId(), claims.issuedAt())) {
            // 链撤销后签发于 cutoff 之前的 RT 同样拦下：否则攻击者用撤销前偷到的 RT
            // 刷新即换出 iat>cutoff 的全新令牌对，整链撤销被绕过（复用检测须在其前，警报优先）
            throw new AuthApiException(HttpStatus.UNAUTHORIZED, AuthErrorCode.REFRESH_INVALID);
        }
        blacklist.markRefreshUsed(claims.jti(), claims.expiresAt());
        return issueTokens(reloadForRefresh(claims));
    }

    public void logout(AccessClaims accessClaims, String refreshToken) {
        if (accessClaims != null) {
            blacklist.revoke(accessClaims.jti(), accessClaims.expiresAt());
        }
        AccessClaims rt = parseRefreshToken(refreshToken);   // RT 无效 → 401（AT 已撤销）
        blacklist.revoke(rt.jti(), rt.expiresAt());
        blacklist.markRefreshUsed(rt.jti(), rt.expiresAt());
    }

    private TokenResponse issueTokens(LoginUser user) {
        return new TokenResponse(
                tokenService.generateAccessToken(user),
                tokenService.generateRefreshToken(user),
                "Bearer",
                props.accessTokenTtl().toSeconds());
    }

    /** 刷新时从库里重载最新角色/禁用状态（jpa.md §3）。 */
    private LoginUser reloadForRefresh(AccessClaims claims) {
        LoginUser fresh;
        try {
            fresh = (LoginUser) userDetailsService.loadUserByUsername(claims.username());
        } catch (UsernameNotFoundException e) {
            throw new AuthApiException(HttpStatus.UNAUTHORIZED, AuthErrorCode.REFRESH_INVALID);
        }
        if (!fresh.isEnabled()) {
            throw new AuthApiException(HttpStatus.UNAUTHORIZED, AuthErrorCode.USER_DISABLED);
        }
        return fresh;
    }

    private AccessClaims parseRefreshToken(String token) {
        if (token == null || token.isBlank()) {
            throw new AuthApiException(HttpStatus.UNAUTHORIZED, AuthErrorCode.REFRESH_INVALID,
                    "刷新令牌缺失");
        }
        try {
            return tokenService.parseRefreshToken(token);
        } catch (JwtException | IllegalArgumentException e) {
            throw new AuthApiException(HttpStatus.UNAUTHORIZED, AuthErrorCode.REFRESH_INVALID);
        }
    }
}
