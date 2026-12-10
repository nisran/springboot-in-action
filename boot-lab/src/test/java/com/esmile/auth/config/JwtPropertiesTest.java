package com.esmile.auth.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class JwtPropertiesTest {

    private static final Duration AT = Duration.ofMinutes(30);
    private static final Duration RT = Duration.ofDays(7);
    private static final Duration CACHE = Duration.ofSeconds(5);

    @Test
    void acceptsStrongBase64Secret() {
        var props = new JwtProperties(base64(32), "iss", AT, RT, CACHE);
        assertThat(props.issuer()).isEqualTo("iss");
    }

    @Test
    void rejectsWeakSecret() {
        assertThatThrownBy(() -> new JwtProperties(base64(16), "iss", AT, RT, CACHE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("256");
    }

    @Test
    void rejectsNonBase64Secret() {
        assertThatThrownBy(() -> new JwtProperties("not-base64!!", "iss", AT, RT, CACHE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Base64");
    }

    @Test
    void rejectsBlankFieldsAndNonPositiveTtl() {
        assertThatThrownBy(() -> new JwtProperties(" ", "iss", AT, RT, CACHE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new JwtProperties(base64(32), "iss", Duration.ZERO, RT, CACHE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new JwtProperties(base64(32), "iss", AT, Duration.ofDays(-1), CACHE))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static String base64(int bytes) {
        return Base64.getEncoder().encodeToString(new byte[bytes]);
    }
}
