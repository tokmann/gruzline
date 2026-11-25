package ru.tms.order.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * Статусы заявки и допустимые переходы между ними (паттерн «Состояние»).
 * CARRIER_PENDING — промежуточный статус на время саги назначения перевозчика.
 */
public enum OrderStatus {
    DRAFT, PUBLISHED, CARRIER_PENDING, ASSIGNED, IN_PROGRESS, COMPLETED, CANCELLED;

    public Set<OrderStatus> next() {
        return switch (this) {
            case DRAFT -> EnumSet.of(PUBLISHED, CANCELLED);
            case PUBLISHED -> EnumSet.of(CARRIER_PENDING, CANCELLED);
            case CARRIER_PENDING -> EnumSet.of(ASSIGNED, PUBLISHED);
            case ASSIGNED -> EnumSet.of(IN_PROGRESS, CANCELLED);
            case IN_PROGRESS -> EnumSet.of(COMPLETED);
            case COMPLETED, CANCELLED -> EnumSet.noneOf(OrderStatus.class);
        };
    }

    public boolean canTransitionTo(OrderStatus target) {
        return next().contains(target);
    }

    /** Статус заявки, соответствующий статусу рейса из события TripStatusChanged. */
    public static OrderStatus forTripStatus(String tripStatus) {
        return switch (tripStatus) {
            case "LOADING", "IN_TRANSIT", "DELAYED", "UNLOADING", "DELIVERED" -> IN_PROGRESS;
            case "CLOSED" -> COMPLETED;
            default -> null;
        };
    }
}
