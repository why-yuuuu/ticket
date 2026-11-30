package com.curtain.ticket.config;

import jakarta.validation.constraints.NotBlank;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, Hold hold, Cors cors, Payment payment) {

    public record Jwt(String secret, Duration ttl) {
    }

    public record Hold(Duration ttl) {
    }

    public record Cors(List<String> allowedOrigins) {
    }

    public record Payment(String callbackSecret) {
    }
}

