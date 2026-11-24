package ru.tms.identity.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "vehicles")
public class Vehicle {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "company_id", nullable = false)
    private UUID companyId;

    @Column(name = "plate_number", nullable = false, length = 12, unique = true)
    private String plateNumber;

    @Column(nullable = false, length = 100)
    private String model;

    @Enumerated(EnumType.STRING)
    @Column(name = "body_type", nullable = false, length = 20)
    private BodyType bodyType;

    @Column(name = "capacity_kg", nullable = false)
    private int capacityKg;

    @Column(name = "volume_m3", nullable = false, precision = 6, scale = 1)
    private BigDecimal volumeM3;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    protected Vehicle() {
    }

    public Vehicle(UUID companyId, String plateNumber, String model, BodyType bodyType, int capacityKg, BigDecimal volumeM3) {
        this.companyId = companyId;
        this.plateNumber = plateNumber;
        this.model = model;
        this.bodyType = bodyType;
        this.capacityKg = capacityKg;
        this.volumeM3 = volumeM3;
    }

    public UUID getId() { return id; }
    public UUID getCompanyId() { return companyId; }
    public String getPlateNumber() { return plateNumber; }
    public String getModel() { return model; }
    public BodyType getBodyType() { return bodyType; }
    public int getCapacityKg() { return capacityKg; }
    public BigDecimal getVolumeM3() { return volumeM3; }
    public boolean isActive() { return active; }
}
