package com.curtain.ticket.coupon;

import java.time.LocalDateTime;

public final class CouponRules {

    private CouponRules() {
    }

    public static boolean templateUsable(
            String status,
            LocalDateTime startsAt,
            LocalDateTime endsAt,
            LocalDateTime now) {
        return "ACTIVE".equals(status)
                && startsAt != null
                && endsAt != null
                && !now.isBefore(startsAt)
                && now.isBefore(endsAt);
    }

    public static boolean meetsMinimum(int originalAmount, int minSpend) {
        return originalAmount >= minSpend;
    }

    public static int payableAmount(int originalAmount, int discountAmount) {
        if (originalAmount < 0 || discountAmount < 0) {
            throw new IllegalArgumentException("amount must not be negative");
        }
        return Math.max(0, originalAmount - discountAmount);
    }
}
