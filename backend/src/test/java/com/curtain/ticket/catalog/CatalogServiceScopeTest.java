package com.curtain.ticket.catalog;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.curtain.ticket.admin.CinemaAdminMapper;
import com.curtain.ticket.common.api.BusinessException;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class CatalogServiceScopeTest {

    private final MovieMapper movieMapper = mock(MovieMapper.class);
    private final CinemaMapper cinemaMapper = mock(CinemaMapper.class);
    private final CinemaAdminMapper cinemaAdminMapper = mock(CinemaAdminMapper.class);
    private final CatalogService service = new CatalogService(
            movieMapper, cinemaMapper, cinemaAdminMapper);

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void operatorWithoutCinemaMappingCannotCreateMovie() {
        authenticateAs(42L);
        when(cinemaAdminMapper.countForUser(42L)).thenReturn(0);

        assertThatThrownBy(() -> service.createMovie(request()))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> org.assertj.core.api.Assertions.assertThat(error.code())
                                .isEqualTo("CINEMA_SCOPE_DENIED"));

        verifyNoInteractions(movieMapper);
    }

    @Test
    void operatorWithoutCinemaMappingCannotChangeMovieStatus() {
        authenticateAs(42L);
        when(cinemaAdminMapper.countForUser(42L)).thenReturn(0);

        assertThatThrownBy(() -> service.updateMovieStatus(5L, "OFFLINE"))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> org.assertj.core.api.Assertions.assertThat(error.code())
                                .isEqualTo("CINEMA_SCOPE_DENIED"));

        verifyNoInteractions(movieMapper);
    }

    private CatalogController.AdminMovieRequest request() {
        return new CatalogController.AdminMovieRequest(
                "测试影片", "Test Movie", null, null, "简介", 120,
                null, "剧情", "导演", "演员");
    }

    private void authenticateAs(long userId) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, List.of()));
    }
}
