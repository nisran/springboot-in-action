package com.esmile.auth.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootTest
class DatabaseUserDetailsServiceTest {

    @Autowired
    DatabaseUserDetailsService userDetailsService;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Test
    void loadsAdminFromSeed() {
        UserDetails admin = userDetailsService.loadUserByUsername("admin");

        assertThat(admin.getUsername()).isEqualTo("admin");
        assertThat(admin.isEnabled()).isTrue();
        assertThat(admin.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_ADMIN");
        assertThat(passwordEncoder.matches("123456", admin.getPassword())).isTrue();
        assertThat(admin.toString()).contains("username=admin").doesNotContain(admin.getPassword());
    }

    @Test
    void disabledUserStaysDisabled() {
        UserDetails disabled = userDetailsService.loadUserByUsername("disabled");
        assertThat(disabled.isEnabled()).isFalse();
    }

    @Test
    void unknownUserThrows() {
        assertThatThrownBy(() -> userDetailsService.loadUserByUsername("nobody"))
                .isInstanceOf(UsernameNotFoundException.class);
    }
}
