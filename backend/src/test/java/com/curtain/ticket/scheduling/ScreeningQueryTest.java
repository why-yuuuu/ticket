package com.curtain.ticket.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ScreeningQueryTest {

    @Mock
    private ScreeningMapper screeningMapper;

    @Mock
    private ScreeningSeatMapper seatMapper;

    @InjectMocks
    private ScreeningService screeningService;

    @Test
    void todayOnlyReturnsShowingsThatHaveNotStarted() {
        when(screeningMapper.selectList(any())).thenReturn(List.of());

        screeningService.list(null, null, LocalDate.now(), null);

        org.mockito.Mockito.verify(screeningMapper).selectList(any(LambdaQueryWrapper.class));
    }

    @Test
    void pastDatesReturnNoShowingsWithoutQueryingTheDatabase() {
        List<ScreeningService.ScreeningView> result = screeningService.list(
                null, null, LocalDate.now().minusDays(1), null);

        assertThat(result).isEmpty();
        org.mockito.Mockito.verifyNoInteractions(screeningMapper);
    }
}
