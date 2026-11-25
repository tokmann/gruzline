package ru.tms.order.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "route_points")
public class RoutePoint {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private Order order;

    @Column(nullable = false)
    private short seq;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PointType type;

    @Column(nullable = false, length = 100)
    private String city;

    @Column(length = 300)
    private String address;

    private Double lat;
    private Double lon;

    @Column(name = "planned_at", nullable = false)
    private Instant plannedAt;

    protected RoutePoint() {
    }

    public RoutePoint(Order order, short seq, PointType type, String city, String address, Double lat, Double lon, Instant plannedAt) {
        this.order = order;
        this.seq = seq;
        this.type = type;
        this.city = city;
        this.address = address;
        this.lat = lat;
        this.lon = lon;
        this.plannedAt = plannedAt;
    }

    public short getSeq() { return seq; }
    public PointType getType() { return type; }
    public String getCity() { return city; }
    public String getAddress() { return address; }
    public Double getLat() { return lat; }
    public Double getLon() { return lon; }
    public Instant getPlannedAt() { return plannedAt; }
}
