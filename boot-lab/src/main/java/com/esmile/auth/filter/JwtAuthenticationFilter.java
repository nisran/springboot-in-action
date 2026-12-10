package com.esmile.auth.filter;

import com.esmile.auth.model.AccessClaims;
import com.esmile.auth.model.LoginUser;
import com.esmile.auth.service.TokenBlacklistService;
import com.esmile.auth.service.TokenService;
import com.esmile.auth.support.AuthErrorAttributes;
import com.esmile.auth.support.AuthErrorCode;
import com.esmile.shop.enums.AppRole;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.IncorrectClaimException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 全局认证入口（spring-security.md §4）：只把 Bearer token 翻译成 Authentication，
 * 从不写响应、不决定放行；失败只塞 request attribute 并清上下文，交给 EntryPoint。
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final TokenService tokenService;
    private final TokenBlacklistService blacklist;

    public JwtAuthenticationFilter(TokenService tokenService, TokenBlacklistService blacklist) {
        this.tokenService = tokenService;
        this.blacklist = blacklist;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String token = resolveBearerToken(request);
        if (token == null || SecurityContextHolder.getContext().getAuthentication() != null) {
            chain.doFilter(request, response);
            return;
        }
        try {
            authenticate(request, token);
        } catch (JwtException | IllegalArgumentException e) {
            reject(request, resolveErrorCode(e));
        }
        chain.doFilter(request, response);
    }

    /**
     * 解析 token → 黑名单检查 → 建立认证上下文；任何失败只抛出，由调用方统一降级。
     */
    private void authenticate(HttpServletRequest request, String token)
            throws JwtException, IllegalArgumentException {
        AccessClaims claims = tokenService.parseAccessToken(token);
        if (blacklist.isRevoked(claims.jti())
                || blacklist.revokedBefore(claims.userId(), claims.issuedAt())) {
            reject(request, AuthErrorCode.TOKEN_REVOKED);
            return;
        }
        LoginUser principal = toLoginUser(claims);
        var authentication = new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities());
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentication);
        // 用于logout api，避免重复解析
        request.setAttribute(AuthErrorAttributes.ACCESS_CLAIMS, claims);
    }

    private static void reject(HttpServletRequest request, AuthErrorCode code) {
        request.setAttribute(AuthErrorAttributes.ERROR_CODE, code);
        SecurityContextHolder.clearContext();
    }

    private static String resolveBearerToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            return null;
        }
        String token = header.substring(BEARER_PREFIX.length()).trim();
        return token.isEmpty() ? null : token;
    }

    private static LoginUser toLoginUser(AccessClaims claims) {
        Set<AppRole> roles = claims.roles().stream()
                .map(AppRole::valueOf)                    // 非法角色名 → IllegalArgumentException → TOKEN_INVALID
                .collect(Collectors.toSet());
        return LoginUser.of(claims.userId(), claims.username(), null, true, roles);
    }

    private static AuthErrorCode resolveErrorCode(Exception e) {
        if (e instanceof ExpiredJwtException) {
            return AuthErrorCode.TOKEN_EXPIRED;
        }
        if (e instanceof IncorrectClaimException ice
                && TokenService.CLAIM_TOKEN_TYPE.equals(ice.getClaimName())) {
            return AuthErrorCode.TOKEN_TYPE_MISMATCH;
        }
        return AuthErrorCode.TOKEN_INVALID;
    }
}
