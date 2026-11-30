package com.curtain.ticket.booking;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class OrderStateMachineTest {

    @Test
    void definesOnlyTheAllowedHappyPath() {
        assertThat(OrderStatus.PENDING_PAYMENT.canTransitionTo(OrderStatus.PAID)).isTrue();
        assertThat(OrderStatus.PAID.canTransitionTo(OrderStatus.TICKET_ISSUED)).isTrue();
        assertThat(OrderStatus.TICKET_ISSUED.canTransitionTo(OrderStatus.USED)).isTrue();
        assertThat(OrderStatus.PENDING_PAYMENT.canTransitionTo(OrderStatus.CLOSED)).isTrue();
        assertThat(OrderStatus.CLOSED.canTransitionTo(OrderStatus.PAID)).isFalse();
    }
}

