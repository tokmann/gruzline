package ru.tms.trip.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** Контрольная точка маршрута — запись временного ряда (только добавление, чтение по времени). */
@Entity
@Table(name = "checkpoints")
public class Checkpoint {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "trip_id", nullable = false)
    private UUID tripId;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt = Instant.now();

    @Column(nullable = false)
    private double lat;

    @Column(nullable = false)
    private double lon;

    @Column(length = 300)
    private String note;

    protected Checkpoint() {
    }

    public Checkpoint(UUID tripId, double lat, double lon, String note) {
        this.tripId = tripId;
        this.lat = lat;
        this.lon = lon;
        this.note = note;
    }

    public UUID getTripId() { return tripId; }
    public Instant getRecordedAt() { return recordedAt; }
    public double getLat() { return lat; }
    public double getLon() { return lon; }
    public String getNote() { return note; }
}
