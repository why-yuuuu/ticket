package com.curtain.ticket.coupon;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class CouponRulesTest {

    private final LocalDateTime now = LocalDateTime.of(2026, 11, 30, 12, 0);

    @Test
    void onlyAcceptsAnActiveTemplateInsideItsWindow() {
        assertThat(CouponRules.templateUsable(
                "ACTIVE", now.minusDays(1), now.plusDays(1), now)).isTrue();
        assertThat(CouponRules.templateUsable(
                "INACTIVE", now.minusDays(1), now.plusDays(1), now)).isFalse();
        assertThat(CouponRules.templateUsable(
                "ACTIVE", now.plusMinutes(1), now.plusDays(1), now)).isFalse();
        assertThat(CouponRules.templateUsable(
                "ACTIVE", now.minusDays(1), now, now)).isFalse();
    }

    @Test
    void enforcesThresholdAndNeverReturnsNegativePayableAmount() {
        assertThat(CouponRules.meetsMinimum(5800, 5800)).isTrue();
        assertThat(CouponRules.meetsMinimum(5799, 5800)).isFalse();
        assertThat(CouponRules.payableAmount(4600, 1200)).isEqualTo(3400);
        assertThat(CouponRules.payableAmount(900, 1200)).isZero();
    }
}
