package com.curtain.ticket.coupon;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.curtain.ticket.admin.CinemaAdminMapper;
import com.curtain.ticket.catalog.CinemaMapper;
import com.curtain.ticket.common.api.BusinessException;
import com.curtain.ticket.scheduling.ScreeningMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;

class CouponClaimValidationTest {

    private final CouponTemplateMapper templateMapper = mock(CouponTemplateMapper.class);
    private final CouponClaimMapper claimMapper = mock(CouponClaimMapper.class);
    private final CinemaMapper cinemaMapper = mock(CinemaMapper.class);
    private final ScreeningMapper screeningMapper = mock(ScreeningMapper.class);
    private final CinemaAdminMapper cinemaAdminMapper = mock(CinemaAdminMapper.class);
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final CouponService service = new CouponService(
            templateMapper, claimMapper, cinemaMapper, screeningMapper, cinemaAdminMapper, redis);

    @Test
    void rejectsASecondClaimForTheSameUserBeforeTouchingRedisOrStock() {
        CouponTemplate template = activeTemplate();
        when(templateMapper.selectById(21L)).thenReturn(template);
        when(claimMapper.selectOne(any())).thenReturn(new CouponClaim(
                5L, 21L, 7L, "AVAILABLE", LocalDateTime.now(), null, LocalDateTime.now()));

        assertThatThrownBy(() -> service.claim(7L, 21L))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.code()).isEqualTo("COUPON_ALREADY_CLAIMED"));

        verify(templateMapper, never()).decreaseStock(anyLong());
        verify(redis, never()).execute(any(), any(), anyString());
    }

    @Test
    void refusesToLockTheSameCouponTwiceForAnOrder() {
        when(claimMapper.selectOne(any())).thenReturn(new CouponClaim(
                5L, 21L, 7L, "LOCKED", LocalDateTime.now(), null, LocalDateTime.now()));

        assertThatThrownBy(() -> service.lockForOrder(7L, 5L, 1L, 8000))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.code()).isEqualTo("COUPON_NOT_AVAILABLE"));

        verify(claimMapper, never()).lock(anyLong(), anyLong());
    }

    @Test
    void availableCouponsExposeCinemaIdForPaymentPageFiltering() {
        CouponTemplate template = activeTemplate();
        CouponClaim claim = new CouponClaim(
                5L, 21L, 7L, "AVAILABLE", LocalDateTime.now(), null, LocalDateTime.now());
        when(claimMapper.selectList(any())).thenReturn(List.of(claim));
        when(templateMapper.selectById(21L)).thenReturn(template);
        when(cinemaMapper.selectById(1L))
                .thenReturn(new com.curtain.ticket.catalog.Cinema(
                        1L, "310000", "测试影院", "测试路", null, null, null, "ACTIVE"));

        var coupons = service.availableForCinema(7L, 1L);

        assertThat(coupons).hasSize(1);
        assertThat(coupons.getFirst().cinemaId()).isEqualTo(1L);
    }

    private CouponTemplate activeTemplate() {
        LocalDateTime now = LocalDateTime.now();
        return new CouponTemplate(21L, 1L, "测试券", 1200, 5800,
                10, 10, now.minusHours(1), now.plusDays(1), "ACTIVE", 2L, now, now);
    }
}
