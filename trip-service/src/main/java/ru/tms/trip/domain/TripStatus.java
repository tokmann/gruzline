package ru.tms.trip.domain;

import java.util.EnumSet;
import java.util.Set;

public enum TripStatus {
    PLANNED, LOADING, IN_TRANSIT, DELAYED, UNLOADING, DELIVERED, CLOSED, CANCELLED;

    /** Статусы, в которых транспортное средство занято рейсом. */
    public static final Set<TripStatus> ACTIVE = EnumSet.of(PLANNED, LOADING, IN_TRANSIT, DELAYED, UNLOADING);
}
