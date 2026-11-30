package com.curtain.ticket.booking;

import java.util.Set;

public enum OrderStatus {
    PENDING_PAYMENT(Set.of("PAID", "CLOSED")),
    PAID(Set.of("TICKET_ISSUED", "REFUNDING")),
    TICKET_ISSUED(Set.of("USED", "REFUNDING")),
    USED(Set.of()),
    CLOSED(Set.of()),
    REFUNDING(Set.of("REFUNDED")),
    REFUNDED(Set.of());

    private final Set<String> allowedTargets;

    OrderStatus(Set<String> allowedTargets) {
        this.allowedTargets = allowedTargets;
    }

    public boolean canTransitionTo(OrderStatus target) {
        return allowedTargets.contains(target.name());
    }
}

