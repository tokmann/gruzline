package ru.tms.order.domain;

import jakarta.persistence.*;
import ru.tms.common.error.ApiException;
import ru.tms.common.error.ErrorCode;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Отклик перевозчика на заявку. */
@Entity
@Table(name = "offers")
public class Offer {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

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

    @Column(name = "proposed_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal proposedPrice;

    @Column(length = 1000)
    private String comment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private OfferStatus status = OfferStatus.PENDING;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected Offer() {
    }

    public Offer(UUID orderId, UUID carrierCompanyId, String carrierCompanyName, UUID vehicleId, String vehiclePlate,
                 String vehicleModel, BigDecimal proposedPrice, String comment, UUID createdBy) {
        this.orderId = orderId;
        this.carrierCompanyId = carrierCompanyId;
        this.carrierCompanyName = carrierCompanyName;
        this.vehicleId = vehicleId;
        this.vehiclePlate = vehiclePlate;
        this.vehicleModel = vehicleModel;
        this.proposedPrice = proposedPrice;
        this.comment = comment;
        this.createdBy = createdBy;
    }

    public void accept() {
        if (status != OfferStatus.PENDING) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION, "Отклик уже обработан (статус " + status + ")");
        }
        status = OfferStatus.ACCEPTED;
    }

    public void reject() {
        status = OfferStatus.REJECTED;
    }

    public UUID getId() { return id; }
    public UUID getOrderId() { return orderId; }
    public UUID getCarrierCompanyId() { return carrierCompanyId; }
    public String getCarrierCompanyName() { return carrierCompanyName; }
    public UUID getVehicleId() { return vehicleId; }
    public String getVehiclePlate() { return vehiclePlate; }
    public String getVehicleModel() { return vehicleModel; }
    public BigDecimal getProposedPrice() { return proposedPrice; }
    public String getComment() { return comment; }
    public OfferStatus getStatus() { return status; }
    public UUID getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
}
