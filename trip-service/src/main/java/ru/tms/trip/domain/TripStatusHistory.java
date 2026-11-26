package ru.tms.trip.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "trip_status_history")
public class TripStatusHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "trip_id", nullable = false)
    private UUID tripId;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 12)
    private TripStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 12)
    private TripStatus toStatus;

    @Column(name = "actor_user_id")
    private UUID actorUserId;

    @Column(name = "actor_name", length = 200)
    private String actorName;

    @Column(length = 500)
    private String comment;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt = Instant.now();

    protected TripStatusHistory() {
    }

    public TripStatusHistory(UUID tripId, TripStatus fromStatus, TripStatus toStatus, UUID actorUserId, String actorName,
                             String comment) {
        this.tripId = tripId;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.actorUserId = actorUserId;
        this.actorName = actorName;
        this.comment = comment;
    }

    public TripStatus getFromStatus() { return fromStatus; }
    public TripStatus getToStatus() { return toStatus; }
    public String getActorName() { return actorName; }
    public String getComment() { return comment; }
    public Instant getChangedAt() { return changedAt; }
}
