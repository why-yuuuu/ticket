package com.curtain.ticket.admin;

public record AdminMetrics(
        long pendingPickupCount,
        long pendingPaymentCount,
        long expiredPaymentCount,
        double occupancyRate) {
}
