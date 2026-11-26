package ru.tms.trip.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import ru.tms.trip.domain.Trip;
import ru.tms.trip.domain.TripStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TripRepository extends JpaRepository<Trip, UUID>, JpaSpecificationExecutor<Trip> {
    Optional<Trip> findByOfferId(UUID offerId);

    Optional<Trip> findFirstByOrderIdAndStatusNot(UUID orderId, TripStatus status);

    @Query("SELECT t.status, count(t) FROM Trip t GROUP BY t.status")
    List<Object[]> countByStatus();
}
