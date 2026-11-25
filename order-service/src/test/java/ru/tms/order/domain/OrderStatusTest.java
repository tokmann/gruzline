package ru.tms.order.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ru.tms.common.error.ApiException;
import ru.tms.common.error.ErrorCode;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Жизненный цикл заявки")
class OrderStatusTest {

    @ParameterizedTest(name = "{0} → {1}: {2}")
    @CsvSource({
            "DRAFT, PUBLISHED, true",
            "DRAFT, ASSIGNED, false",
            "PUBLISHED, CARRIER_PENDING, true",
            "CARRIER_PENDING, ASSIGNED, true",
            "CARRIER_PENDING, PUBLISHED, true",
            "ASSIGNED, IN_PROGRESS, true",
            "IN_PROGRESS, COMPLETED, true",
            "COMPLETED, CANCELLED, false",
            "CANCELLED, PUBLISHED, false"})
    void transitions(OrderStatus from, OrderStatus to, boolean allowed) {
        assertThat(from.canTransitionTo(to)).isEqualTo(allowed);
    }

    @Test
    @DisplayName("статус заявки следует за статусом рейса")
    void forTripStatus() {
        assertThat(OrderStatus.forTripStatus("LOADING")).isEqualTo(OrderStatus.IN_PROGRESS);
        assertThat(OrderStatus.forTripStatus("DELIVERED")).isEqualTo(OrderStatus.IN_PROGRESS);
        assertThat(OrderStatus.forTripStatus("CLOSED")).isEqualTo(OrderStatus.COMPLETED);
        assertThat(OrderStatus.forTripStatus("PLANNED")).isNull();
    }

    @Test
    @DisplayName("повторная публикация отклоняется с кодом INVALID_TRANSITION")
    void publishTwice() {
        Order order = newOrder();
        order.publish();
        assertThatThrownBy(order::publish)
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).code()).isEqualTo(ErrorCode.INVALID_TRANSITION);
    }

    @Test
    @DisplayName("компенсация резерва возвращает заявку на биржу")
    void releaseReservation() {
        Order order = newOrder();
        order.publish();
        order.reserveFor(UUID.randomUUID());
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CARRIER_PENDING);
        order.releaseReservation();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PUBLISHED);
        assertThat(order.getAcceptedOfferId()).isNull();
    }

    @Test
    @DisplayName("устаревшее событие рейса не откатывает статус заявки")
    void staleTripEventIgnored() {
        Order order = newOrder();
        order.publish();
        order.reserveFor(UUID.randomUUID());
        order.assign(UUID.randomUUID());
        assertThat(order.applyTripStatus("CLOSED")).isFalse();      // ASSIGNED → COMPLETED недопустим
        assertThat(order.applyTripStatus("LOADING")).isTrue();
        assertThat(order.applyTripStatus("IN_TRANSIT")).isFalse();   // уже IN_PROGRESS
        assertThat(order.applyTripStatus("CLOSED")).isTrue();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.COMPLETED);
    }

    static Order newOrder() {
        return new Order("ORD-2026-000001", UUID.randomUUID(), "ООО «Тест»", UUID.randomUUID(), Instant.now(),
                Instant.now().plusSeconds(86400), new BigDecimal("50000"), "RUB", null);
    }
}
