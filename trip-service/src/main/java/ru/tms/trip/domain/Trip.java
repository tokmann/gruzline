package ru.tms.trip.domain;

import jakarta.persistence.*;
import ru.tms.common.security.Role;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Рейс. Сведения о заявке, компаниях и ТС сохраняются копией на момент назначения:
 * Trip Service отвечает на запросы без обращения к другим сервисам.
 */
@Entity
@Table(name = "trips")
public class Trip {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Column(name = "offer_id", nullable = false, unique = true)
    private UUID offerId;

    @Column(name = "order_number", nullable = false, length = 20)
    private String orderNumber;

    @Column(name = "shipper_company_id", nullable = false)
    private UUID shipperCompanyId;

    @Column(name = "shipper_company_name", nullable = false, length = 200)
    private String shipperCompanyName;

    @Column(name = "carrier_company_id", nullable = false)
    private UUID carrierCompanyId;

    @Column(name = "carrier_company_name", nullable = false, length = 200)
    private String carrierCompanyName;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(name = "vehicle_plate", nullable = false, length = 12)
    private String vehiclePlate;

    @Column(name = "vehicle_model", nullable = false, length = 100)
    private String vehicleModel;

    @Column(name = "from_city", nullable = false, length = 100)
    private String fromCity;

    @Column(name = "to_city", nullable = false, length = 100)
    private String toCity;

    @Column(name = "cargo_summary", length = 500)
    private String cargoSummary;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private TripStatus status = TripStatus.PLANNED;

    @Column(name = "waybill_signed", nullable = false)
    private boolean waybillSigned;

    @Column(name = "planned_start", nullable = false)
    private Instant plannedStart;

    @Column(name = "planned_end", nullable = false)
    private Instant plannedEnd;

    @Version
    private long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected Trip() {
    }

    public Trip(UUID orderId, UUID offerId, String orderNumber, UUID shipperCompanyId, String shipperCompanyName,
                UUID carrierCompanyId, String carrierCompanyName, UUID vehicleId, String vehiclePlate, String vehicleModel,
                String fromCity, String toCity, String cargoSummary, BigDecimal price, Instant plannedStart, Instant plannedEnd) {
        this.orderId = orderId;
        this.offerId = offerId;
        this.orderNumber = orderNumber;
        this.shipperCompanyId = shipperCompanyId;
        this.shipperCompanyName = shipperCompanyName;
        this.carrierCompanyId = carrierCompanyId;
        this.carrierCompanyName = carrierCompanyName;
        this.vehicleId = vehicleId;
        this.vehiclePlate = vehiclePlate;
        this.vehicleModel = vehicleModel;
        this.fromCity = fromCity;
        this.toCity = toCity;
        this.cargoSummary = cargoSummary;
        this.price = price;
        this.plannedStart = plannedStart;
        this.plannedEnd = plannedEnd;
    }

    /** Смена статуса с проверкой по диаграмме состояний. */
    public TripStatus changeStatus(TripStatus target, Role role) {
        TripStateMachine.check(status, target, role, waybillSigned);
        TripStatus previous = status;
        status = target;
        updatedAt = Instant.now();
        return previous;
    }

    /** Отмена рейса — компенсирующая транзакция саги назначения (выполняется системой). */
    public TripStatus cancelBySystem() {
        TripStatus previous = status;
        status = TripStatus.CANCELLED;
        updatedAt = Instant.now();
        return previous;
    }

    public void markWaybillSigned() {
        waybillSigned = true;
        updatedAt = Instant.now();
    }

    public boolean isParticipant(UUID companyId) {
        return companyId != null && (companyId.equals(shipperCompanyId) || companyId.equals(carrierCompanyId));
    }

    public UUID getId() { return id; }
    public UUID getOrderId() { return orderId; }
    public UUID getOfferId() { return offerId; }
    public String getOrderNumber() { return orderNumber; }
    public UUID getShipperCompanyId() { return shipperCompanyId; }
    public String getShipperCompanyName() { return shipperCompanyName; }
    public UUID getCarrierCompanyId() { return carrierCompanyId; }
    public String getCarrierCompanyName() { return carrierCompanyName; }
    public UUID getVehicleId() { return vehicleId; }
    public String getVehiclePlate() { return vehiclePlate; }
    public String getVehicleModel() { return vehicleModel; }
    public String getFromCity() { return fromCity; }
    public String getToCity() { return toCity; }
    public String getCargoSummary() { return cargoSummary; }
    public BigDecimal getPrice() { return price; }
    public TripStatus getStatus() { return status; }
    public boolean isWaybillSigned() { return waybillSigned; }
    public Instant getPlannedStart() { return plannedStart; }
    public Instant getPlannedEnd() { return plannedEnd; }
    public long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
