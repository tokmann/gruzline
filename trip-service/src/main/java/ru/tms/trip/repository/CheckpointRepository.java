package ru.tms.trip.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.tms.trip.domain.Checkpoint;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CheckpointRepository extends JpaRepository<Checkpoint, Long> {
    List<Checkpoint> findByTripIdOrderByRecordedAtDesc(UUID tripId);

    Optional<Checkpoint> findFirstByTripIdOrderByRecordedAtDesc(UUID tripId);
}
