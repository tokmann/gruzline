package ru.tms.order.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "cargo_items")
public class CargoItem {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private Order order;

    @Column(nullable = false, length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "cargo_type", nullable = false, length = 20)
    private CargoType cargoType;

    @Column(name = "weight_kg", nullable = false, precision = 10, scale = 1)
    private BigDecimal weightKg;

    @Column(name = "volume_m3", precision = 6, scale = 1)
    private BigDecimal volumeM3;

    @Column(length = 60)
    private String packaging;

    protected CargoItem() {
    }

    public CargoItem(Order order, String name, CargoType cargoType, BigDecimal weightKg, BigDecimal volumeM3, String packaging) {
        this.order = order;
        this.name = name;
        this.cargoType = cargoType;
        this.weightKg = weightKg;
        this.volumeM3 = volumeM3;
        this.packaging = packaging;
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public CargoType getCargoType() { return cargoType; }
    public BigDecimal getWeightKg() { return weightKg; }
    public BigDecimal getVolumeM3() { return volumeM3; }
    public String getPackaging() { return packaging; }
}
