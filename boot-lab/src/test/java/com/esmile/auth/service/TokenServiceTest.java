package com.esmile.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.esmile.auth.config.JwtProperties;
import com.esmile.auth.model.AccessClaims;
import com.esmile.auth.model.LoginUser;
import com.esmile.shop.enums.AppRole;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.IncorrectClaimException;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;

class TokenServiceTest {

    private static final String SECRET = Base64.getEncoder().encodeToString(new byte[32]);
    private static final String ISSUER = "test-issuer";
    private static final SecretKey KEY = Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET));

    private final JwtProperties props = new JwtProperties(
            SECRET, ISSUER, Duration.ofMinutes(30), Duration.ofDays(7), Duration.ofSeconds(5));
    private final TokenService tokenService = new TokenService(props);
    private final LoginUser user =
            LoginUser.of("1002", "admin", "hash", true, Set.of(AppRole.ROLE_ADMIN));

    @Test
    void accessTokenRoundTrip() {
        AccessClaims claims = tokenService.parseAccessToken(tokenService.generateAccessToken(user));

        assertThat(claims.userId()).isEqualTo("1002");
        assertThat(claims.username()).isEqualTo("admin");
        assertThat(claims.roles()).containsExactly("ROLE_ADMIN");
        assertThat(claims.jti()).isNotBlank();
        assertThat(Duration.between(claims.issuedAt(), claims.expiresAt()))
                .isEqualTo(Duration.ofMinutes(30));
    }

    @Test
    void refreshTokenRoundTripHasNoRoles() {
        AccessClaims claims = tokenService.parseRefreshToken(tokenService.generateRefreshToken(user));

        assertThat(claims.userId()).isEqualTo("1002");
        assertThat(claims.roles()).isEmpty();
        assertThat(Duration.between(claims.issuedAt(), claims.expiresAt()))
                .isEqualTo(Duration.ofDays(7));
    }

    @Test
    void tokenTypesAreNotInterchangeable() {
        String access = tokenService.generateAccessToken(user);
        String refresh = tokenService.generateRefreshToken(user);

        assertThatThrownBy(() -> tokenService.parseRefreshToken(access))
                .isInstanceOf(IncorrectClaimException.class);
        assertThatThrownBy(() -> tokenService.parseAccessToken(refresh))
                .isInstanceOf(IncorrectClaimException.class);
    }

    @Test
    void expiredTokenIsRejected() {
        assertThatThrownBy(() -> tokenService.parseAccessToken(expiredAccessToken()))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void tamperedSignatureIsRejected() {
        String token = tokenService.generateAccessToken(user);
        int sigStart = token.lastIndexOf('.') + 1;
        char replacement = token.charAt(sigStart) == 'A' ? 'B' : 'A';
        String tampered = token.substring(0, sigStart) + replacement + token.substring(sigStart + 1);

        assertThatThrownBy(() -> tokenService.parseAccessToken(tampered))
                .isInstanceOf(SignatureException.class);
    }

    @Test
    void malformedTokenIsRejected() {
        assertThatThrownBy(() -> tokenService.parseAccessToken("not-a-jwt"))
                .isInstanceOf(MalformedJwtException.class);
    }

    @Test
    void wrongIssuerIsRejected() {
        assertThatThrownBy(() -> tokenService.parseAccessToken(accessTokenWithIssuer("evil")))
                .isInstanceOf(IncorrectClaimException.class);
    }

    /** jwt.md MUST 5：手工构造过期 token，不 sleep。 */
    private String expiredAccessToken() {
        Instant past = Instant.now().minus(Duration.ofHours(2));
        return Jwts.builder()
                .issuer(ISSUER)
                .subject("1002")
                .claim(TokenService.CLAIM_USERNAME, "admin")
                .claim(TokenService.CLAIM_ROLES, List.of("ROLE_ADMIN"))
                .claim(TokenService.CLAIM_TOKEN_TYPE, TokenService.TYPE_ACCESS)
                .id(UUID.randomUUID().toString())
                .issuedAt(Date.from(past))
                .expiration(Date.from(past.plus(Duration.ofHours(1))))
                .signWith(KEY, Jwts.SIG.HS256)
                .compact();
    }

    private String accessTokenWithIssuer(String issuer) {
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer(issuer)
                .subject("1002")
                .claim(TokenService.CLAIM_USERNAME, "admin")
                .claim(TokenService.CLAIM_TOKEN_TYPE, TokenService.TYPE_ACCESS)
                .id(UUID.randomUUID().toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(Duration.ofMinutes(5))))
                .signWith(KEY, Jwts.SIG.HS256)
                .compact();
    }
}
