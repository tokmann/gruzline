package ru.tms.order.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.hibernate.annotations.Formula;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import ru.tms.common.error.ApiException;
import ru.tms.common.error.ErrorCode;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Заявка на перевозку — агрегат Order Service. Сама контролирует допустимость смены статуса. */
@Entity
@Table(name = "orders")
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 20, unique = true)
    private String number;

    @Column(name = "shipper_company_id", nullable = false)
    private UUID shipperCompanyId;

    @Column(name = "shipper_company_name", nullable = false, length = 200)
    private String shipperCompanyName;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status = OrderStatus.DRAFT;

    @Column(name = "loading_date", nullable = false)
    private Instant loadingDate;

    @Column(name = "delivery_date", nullable = false)
    private Instant deliveryDate;

    @Column(name = "price_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal priceAmount;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 3)
    private String currency = "RUB";

    @Column(length = 1000)
    private String comment;

    @Column(name = "accepted_offer_id")
    private UUID acceptedOfferId;

    /** Ссылка на рейс в trip_db — без внешнего ключа (Database per Service). */
    @Column(name = "trip_id")
    private UUID tripId;

    @Column(name = "cancel_reason", length = 500)
    private String cancelReason;

    @Version
    private long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("name")
    private List<CargoItem> cargo = new ArrayList<>();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("seq")
    private List<RoutePoint> route = new ArrayList<>();

    @Formula("(SELECT count(*) FROM offers o WHERE o.order_id = id)")
    private int offersCount;

    protected Order() {
    }

    public Order(String number, UUID shipperCompanyId, String shipperCompanyName, UUID createdBy, Instant loadingDate,
                 Instant deliveryDate, BigDecimal priceAmount, String currency, String comment) {
        this.number = number;
        this.shipperCompanyId = shipperCompanyId;
        this.shipperCompanyName = shipperCompanyName;
        this.createdBy = createdBy;
        this.loadingDate = loadingDate;
        this.deliveryDate = deliveryDate;
        this.priceAmount = priceAmount;
        this.currency = currency == null ? "RUB" : currency;
        this.comment = comment;
    }

    public void addCargo(String name, CargoType type, BigDecimal weightKg, BigDecimal volumeM3, String packaging) {
        cargo.add(new CargoItem(this, name, type, weightKg, volumeM3, packaging));
    }

    public void addRoutePoint(PointType type, String city, String address, Double lat, Double lon, Instant plannedAt) {
        route.add(new RoutePoint(this, (short) (route.size() + 1), type, city, address, lat, lon, plannedAt));
    }

    private void moveTo(OrderStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION,
                    "Заявку в статусе " + status + " нельзя перевести в статус " + target);
        }
        status = target;
        updatedAt = Instant.now();
    }

    public void publish() {
        moveTo(OrderStatus.PUBLISHED);
    }

    public void cancel(String reason) {
        moveTo(OrderStatus.CANCELLED);
        cancelReason = reason;
    }

    /** Шаг 1 саги: резервирование заявки за выбранным откликом. */
    public void reserveFor(UUID offerId) {
        moveTo(OrderStatus.CARRIER_PENDING);
        acceptedOfferId = offerId;
    }

    /** Компенсация шага 1: заявка снова доступна перевозчикам. */
    public void releaseReservation() {
        moveTo(OrderStatus.PUBLISHED);
        acceptedOfferId = null;
        tripId = null;
    }

    public void assign(UUID tripId) {
        moveTo(OrderStatus.ASSIGNED);
        this.tripId = tripId;
    }

    /** Синхронизация со статусом рейса; повторные и устаревшие события игнорируются. */
    public boolean applyTripStatus(String tripStatus) {
        OrderStatus target = OrderStatus.forTripStatus(tripStatus);
        if (target == null || target == status || !status.canTransitionTo(target)) {
            return false;
        }
        moveTo(target);
        return true;
    }

    public void rememberTrip(UUID tripId) {
        this.tripId = tripId;
    }

    public String fromCity() {
        return route.isEmpty() ? null : route.getFirst().getCity();
    }

    public String toCity() {
        return route.isEmpty() ? null : route.getLast().getCity();
    }

    public UUID getId() { return id; }
    public String getNumber() { return number; }
    public UUID getShipperCompanyId() { return shipperCompanyId; }
    public String getShipperCompanyName() { return shipperCompanyName; }
    public UUID getCreatedBy() { return createdBy; }
    public OrderStatus getStatus() { return status; }
    public Instant getLoadingDate() { return loadingDate; }
    public Instant getDeliveryDate() { return deliveryDate; }
    public BigDecimal getPriceAmount() { return priceAmount; }
    public String getCurrency() { return currency; }
    public String getComment() { return comment; }
    public UUID getAcceptedOfferId() { return acceptedOfferId; }
    public UUID getTripId() { return tripId; }
    public String getCancelReason() { return cancelReason; }
    public long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public List<CargoItem> getCargo() { return cargo; }
    public List<RoutePoint> getRoute() { return route; }
    public int getOffersCount() { return offersCount; }
}
