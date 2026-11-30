package com.curtain.ticket.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.curtain.ticket.common.api.BusinessException;
import com.curtain.ticket.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserMapper userMapper;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Test
    void registerPersistsTheCustomerRole() {
        when(passwordEncoder.encode("test-password")).thenReturn("encoded");
        when(userMapper.insert(any(AppUser.class))).thenAnswer(invocation -> {
            AppUser user = invocation.getArgument(0);
            user.setId(9L);
            return 1;
        });
        when(userMapper.addRole(9L, "USER")).thenReturn(1);
        when(jwtService.issue(9L, "13912345678", java.util.List.of("USER")))
                .thenReturn("token");

        var service = new AuthService(userMapper, passwordEncoder, jwtService, false);
        var result = service.register("13912345678", "test-password", "新观众");

        verify(userMapper).addRole(9L, "USER");
        assertThat(result.user().roles()).containsExactly("USER");
        assertThat(result.token()).isEqualTo("token");
    }

    @Test
    void demoLoginOnlyAllowsConfiguredDemoPhonesWhenEnabled() {
        var service = new AuthService(userMapper, passwordEncoder, jwtService, true);

        assertThatThrownBy(() -> service.demoLogin("13912345678"))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.code()).isEqualTo("INVALID_DEMO_ACCOUNT"));
    }

    @Test
    void demoLoginStaysClosedByDefault() {
        var service = new AuthService(userMapper, passwordEncoder, jwtService, false);

        assertThatThrownBy(() -> service.demoLogin("13800000001"))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.code()).isEqualTo("DEMO_LOGIN_DISABLED"));
    }
}
