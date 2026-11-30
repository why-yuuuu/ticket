package com.curtain.ticket.identity;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.curtain.ticket.security.ApiAuthenticationEntryPoint;
import com.curtain.ticket.security.JwtAuthenticationFilter;
import com.curtain.ticket.security.JwtService;
import com.curtain.ticket.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class,
        ApiAuthenticationEntryPoint.class})
@TestPropertySource(properties = {
        "app.jwt.secret=curtain-test-secret-only-for-unit-tests",
        "app.jwt.ttl=1h",
        "app.cors.allowed-origins[0]=http://localhost:5173",
        "app.demo-login.enabled=true"
})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @TestConfiguration
    static class PropertiesConfiguration {
        @Bean
        com.curtain.ticket.config.AppProperties appProperties() {
            return new com.curtain.ticket.config.AppProperties(
                    new com.curtain.ticket.config.AppProperties.Jwt(
                            "curtain-test-secret-only-for-unit-tests", java.time.Duration.ofHours(1)),
                    new com.curtain.ticket.config.AppProperties.Hold(java.time.Duration.ofMinutes(10)),
                    new com.curtain.ticket.config.AppProperties.Cors(
                            java.util.List.of("http://localhost:5173")),
                    null);
        }
    }

    @Test
    void capabilitiesAreReadableWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/auth/capabilities"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.demoLoginEnabled").value(true));
    }
}
