package com.esmile.auth.service;

import com.esmile.auth.config.JwtProperties;
import com.esmile.auth.model.AccessClaims;
import com.esmile.auth.model.LoginUser;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.IncorrectClaimException;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

/**
 * Token 层唯一入口（jwt.md §2）：全模块只有本类直接使用 jjwt。
 * 签发/解析双 token；异常按 jwt.md §2.4 表原样抛出，由 Filter/AuthController 映射错误码。
 */
@Service
public class TokenService {

    static final String CLAIM_USERNAME = "username";
    static final String CLAIM_ROLES = "roles";
    /** Filter 需要据此区分 TOKEN_TYPE_MISMATCH，故公开。 */
    public static final String CLAIM_TOKEN_TYPE = "token_type";
    static final String TYPE_ACCESS = "access";
    static final String TYPE_REFRESH = "refresh";

    private static final long CLOCK_SKEW_SECONDS = 60;

    private final JwtProperties props;
    private final SecretKey key;

    public TokenService(JwtProperties props) {
        this.props = props;
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(props.secret()));
    }

    public String generateAccessToken(LoginUser user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer(props.issuer())
                .subject(user.userId())
                .claim(CLAIM_USERNAME, user.username())
                .claim(CLAIM_ROLES, user.roles().stream().map(Enum::name).toList())
                .claim(CLAIM_TOKEN_TYPE, TYPE_ACCESS)
                .id(UUID.randomUUID().toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(props.accessTokenTtl())))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public String generateRefreshToken(LoginUser user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer(props.issuer())
                .subject(user.userId())
                .claim(CLAIM_USERNAME, user.username())
                .claim(CLAIM_TOKEN_TYPE, TYPE_REFRESH)   // 不带 roles：刷新时从库里重载最新角色
                .id(UUID.randomUUID().toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(props.refreshTokenTtl())))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public AccessClaims parseAccessToken(String token) {
        return toAccessClaims(verify(token, TYPE_ACCESS));
    }

    public AccessClaims parseRefreshToken(String token) {
        return toAccessClaims(verify(token, TYPE_REFRESH));
    }

    private Claims verify(String token, String expectedType) {
        Jws<Claims> jws = Jwts.parser()
                .verifyWith(key)                          // 只认 HMAC 家族，alg:none/RSA 直接被拒
                .requireIssuer(props.issuer())
                .clockSkewSeconds(CLOCK_SKEW_SECONDS)
                .build()
                .parseSignedClaims(token);                // 0.12+：会验签
        Claims claims = jws.getPayload();
        String actualType = claims.get(CLAIM_TOKEN_TYPE, String.class);
        if (!expectedType.equals(actualType)) {
            throw new IncorrectClaimException(jws.getHeader(), claims, CLAIM_TOKEN_TYPE, actualType,
                    "token_type 必须为 " + expectedType);
        }
        return claims;
    }

    private static AccessClaims toAccessClaims(Claims claims) {
        Object rawRoles = claims.get(CLAIM_ROLES);
        List<String> roles = rawRoles instanceof Collection<?> values
                ? values.stream().map(String::valueOf).toList()
                : List.of();
        return new AccessClaims(
                claims.getSubject(),
                claims.get(CLAIM_USERNAME, String.class),
                roles,
                claims.getId(),
                claims.getIssuedAt().toInstant(),
                claims.getExpiration().toInstant());
    }
}
