package com.esmile.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.esmile.auth.config.JwtProperties;
import com.esmile.auth.controller.dto.TokenResponse;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

/**
 * T1–T15（PRD §10）：HTTP 层全流程——登录、/me、篡改/过期/类型错用、
 * 刷新旋转、复用检测链撤销、登出全灭、@PreAuthorize 权限分流、AuthContext 取值。
 * 每个 case 自带全新登录（iat > 任何历史 cutoff，互不串扰）；T13 用 @WithMockUser 只测授权分流。
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;      // Jackson 3（tools.jackson）
    @Autowired
    private JwtProperties props;

    // ---------- T1–T3 登录 ----------

    @Test
    void t1_loginReturnsTokenPair() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(1800));
    }

    @Test
    void t2_wrongPasswordIsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
    }

    @Test
    void t3_disabledAccountCannotLogin() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"disabled\",\"password\":\"123456\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("USER_DISABLED"));
    }

    // ---------- T4–T8 访问与 token 异常 ----------

    @Test
    void t4_meWithoutTokenIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void t5_meWithValidAccessToken() throws Exception {
        Tokens tokens = login("admin", "123456");

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tokens.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("admin"))
                .andExpect(jsonPath("$.roles[0]").value("ROLE_ADMIN"));
    }

    @Test
    void t6_tamperedSignatureIsInvalid() throws Exception {
        String access = login("admin", "123456").accessToken();
        int sigStart = access.lastIndexOf('.') + 1;
        char replacement = access.charAt(sigStart) == 'A' ? 'B' : 'A';
        String tampered = access.substring(0, sigStart) + replacement + access.substring(sigStart + 1);

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tampered))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOKEN_INVALID"));
    }

    @Test
    void t7_expiredAccessTokenIsRejected() throws Exception {
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + expiredAccessToken()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOKEN_EXPIRED"));
    }

    @Test
    void t8_refreshTokenOnBusinessApiIsTypeMismatch() throws Exception {
        Tokens tokens = login("admin", "123456");

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tokens.refreshToken()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOKEN_TYPE_MISMATCH"));
    }

    // ---------- T9–T11 刷新旋转与复用检测 ----------

    @Test
    void t9_accessTokenCannotRefresh() throws Exception {
        Tokens tokens = login("admin", "123456");

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"%s\"}".formatted(tokens.accessToken())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_INVALID"));
    }

    @Test
    void t10_validRefreshRotatesTokens() throws Exception {
        Tokens first = login("admin", "123456");

        MvcResult result = mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"%s\"}".formatted(first.refreshToken())))
                .andExpect(status().isOk())
                .andReturn();
        TokenResponse rotated = objectMapper.readValue(
                result.getResponse().getContentAsString(), TokenResponse.class);

        org.assertj.core.api.Assertions.assertThat(rotated.accessToken())
                .isNotEqualTo(first.accessToken());
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + rotated.accessToken()))
                .andExpect(status().isOk());
    }

    @Test
    void t11_refreshReuseDetectsTheftAndRevokesChain() throws Exception {
        Tokens first = login("admin", "123456");
        MvcResult result = mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"%s\"}".formatted(first.refreshToken())))
                .andExpect(status().isOk())
                .andReturn();
        TokenResponse rotated = objectMapper.readValue(
                result.getResponse().getContentAsString(), TokenResponse.class);

        // cutoff 截到秒：等跨过秒边界，链撤销才能覆盖 iat=当前秒 签发的 token
        Thread.sleep(1100);

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"%s\"}".formatted(first.refreshToken())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_REUSE_DETECTED"));

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + first.accessToken()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOKEN_REVOKED"));
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + rotated.accessToken()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOKEN_REVOKED"));

        // PRD T11"新旧 token 全部 401"：签发于 cutoff 之前的新 RT 刷新也必须拦下，
        // 否则旧 RT 刷新一次即换出 iat>cutoff 的全新令牌对，链撤销被绕过
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"%s\"}".formatted(rotated.refreshToken())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_INVALID"));
    }

    // ---------- T12 登出全灭 ----------

    @Test
    void t12_logoutKillsBothTokens() throws Exception {
        Tokens tokens = login("admin", "123456");

        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer " + tokens.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"%s\"}".formatted(tokens.refreshToken())))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tokens.accessToken()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOKEN_REVOKED"));
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"%s\"}".formatted(tokens.refreshToken())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_INVALID"));
    }

    // ---------- T13–T15 权限与 AuthContext ----------

    @Test
    @WithMockUser(roles = "USER")
    void t13_roleUserGetsForbiddenOnAdminApi() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void t14_roleAdminGetsDashboard_and_t15_contextMatchesLoginUser() throws Exception {
        Tokens tokens = login("admin", "123456");

        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + tokens.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("admin"))        // T15 同步取值
                .andExpect(jsonPath("$.asyncUsername").value("admin"));  // T15 异步线程传播
    }

    @Test
    void anonymousGetsUnauthorizedOnAdminApi() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    // ---------- helpers ----------

    private record Tokens(String accessToken, String refreshToken) {
    }

    private Tokens login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn();
        TokenResponse tokens = objectMapper.readValue(
                result.getResponse().getContentAsString(), TokenResponse.class);
        return new Tokens(tokens.accessToken(), tokens.refreshToken());
    }

    /** 手造过期 AT（同密钥同 issuer），过期 1h 远超 60s clock skew，不 sleep。 */
    private String expiredAccessToken() {
        Instant past = Instant.now().minus(Duration.ofHours(2));
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(props.secret()));
        return Jwts.builder()
                .issuer(props.issuer())
                .subject("1002")
                .claim("username", "admin")           // claim 名见 jwt.md §2
                .claim("roles", List.of("ROLE_ADMIN"))
                .claim("token_type", "access")
                .id(UUID.randomUUID().toString())
                .issuedAt(Date.from(past))
                .expiration(Date.from(past.plus(Duration.ofHours(1))))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }
}
