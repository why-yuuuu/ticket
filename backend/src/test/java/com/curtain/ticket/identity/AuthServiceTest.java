package com.curtain.ticket.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.curtain.ticket.common.api.BusinessException;
import com.curtain.ticket.admin.CinemaAdminMapper;
import com.curtain.ticket.catalog.Cinema;
import com.curtain.ticket.catalog.CinemaMapper;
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

    @Mock
    private CinemaMapper cinemaMapper;

    @Mock
    private CinemaAdminMapper cinemaAdminMapper;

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

        var service = new AuthService(userMapper, cinemaMapper, cinemaAdminMapper,
                passwordEncoder, jwtService, false);
        var result = service.register("13912345678", "test-password", "新观众", "USER", null);

        verify(userMapper).addRole(9L, "USER");
        assertThat(result.user().roles()).containsExactly("USER");
        assertThat(result.token()).isEqualTo("token");
    }

    @Test
    void cinemaRegistrationPersistsOperatorRoleAndSingleCinemaBinding() {
        when(cinemaMapper.selectById(3L)).thenReturn(new Cinema(
                3L, "310000", "测试影院", "测试路 1 号", null, null, null, "ACTIVE"));
        when(cinemaAdminMapper.countForCinema(3L)).thenReturn(0);
        when(passwordEncoder.encode("test-password")).thenReturn("encoded");
        when(userMapper.insert(any(AppUser.class))).thenAnswer(invocation -> {
            AppUser user = invocation.getArgument(0);
            user.setId(10L);
            return 1;
        });
        when(userMapper.addRole(10L, "CINEMA_ADMIN")).thenReturn(1);
        when(jwtService.issue(10L, "13912345670", java.util.List.of("CINEMA_ADMIN")))
                .thenReturn("admin-token");

        var service = new AuthService(userMapper, cinemaMapper, cinemaAdminMapper,
                passwordEncoder, jwtService, false);
        var result = service.register(
                "13912345670", "test-password", "影院店长", "CINEMA_ADMIN", 3L);

        verify(cinemaAdminMapper).bindCinema(10L, 3L);
        assertThat(result.user().roles()).containsExactly("CINEMA_ADMIN");
    }

    @Test
    void cinemaRegistrationRejectsAnAlreadyClaimedCinema() {
        when(cinemaMapper.selectById(3L)).thenReturn(new Cinema(
                3L, "310000", "测试影院", "测试路 1 号", null, null, null, "ACTIVE"));
        when(cinemaAdminMapper.countForCinema(3L)).thenReturn(1);

        var service = new AuthService(userMapper, cinemaMapper, cinemaAdminMapper,
                passwordEncoder, jwtService, false);

        assertThatThrownBy(() -> service.register(
                "13912345670", "test-password", "影院店长", "CINEMA_ADMIN", 3L))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.code()).isEqualTo("CINEMA_ALREADY_CLAIMED"));
    }

    @Test
    void demoLoginOnlyAllowsConfiguredDemoPhonesWhenEnabled() {
        var service = new AuthService(userMapper, cinemaMapper, cinemaAdminMapper,
                passwordEncoder, jwtService, true);

        assertThatThrownBy(() -> service.demoLogin("13912345678"))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.code()).isEqualTo("INVALID_DEMO_ACCOUNT"));
    }

    @Test
    void demoLoginStaysClosedByDefault() {
        var service = new AuthService(userMapper, cinemaMapper, cinemaAdminMapper,
                passwordEncoder, jwtService, false);

        assertThatThrownBy(() -> service.demoLogin("13800000001"))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.code()).isEqualTo("DEMO_LOGIN_DISABLED"));
    }
}
