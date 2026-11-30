package com.curtain.ticket.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.curtain.ticket.config.AppProperties;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    @Test
    void roundTripsUserAndRoles() {
        var key = new SecretKeySpec("a-test-secret-that-is-long-enough".getBytes(StandardCharsets.UTF_8),
                "HmacSHA256");
        var service = new JwtService(key, new AppProperties(
                new AppProperties.Jwt("unused", Duration.ofHours(1)),
                new AppProperties.Hold(Duration.ofMinutes(10)),
                new AppProperties.Cors(List.of("http://localhost")),
                new AppProperties.Payment("test-secret")));

        String token = service.issue(42, "13800000001", List.of("USER", "CINEMA_ADMIN"));
        var claims = service.parse(token);

        assertThat(claims.getSubject()).isEqualTo("42");
        assertThat(claims.get("roles", List.class)).contains("USER", "CINEMA_ADMIN");
    }
}

