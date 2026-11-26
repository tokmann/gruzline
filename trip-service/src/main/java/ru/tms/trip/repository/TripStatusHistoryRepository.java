package ru.tms.trip.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.tms.trip.domain.TripStatusHistory;

import java.util.List;
import java.util.UUID;

public interface TripStatusHistoryRepository extends JpaRepository<TripStatusHistory, Long> {
    List<TripStatusHistory> findByTripIdOrderByChangedAtDescIdDesc(UUID tripId);
}
