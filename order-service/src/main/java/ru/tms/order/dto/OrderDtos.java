package ru.tms.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import ru.tms.order.domain.CargoType;
import ru.tms.order.domain.OfferStatus;
import ru.tms.order.domain.OrderStatus;
import ru.tms.order.domain.PointType;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Представления (View) Order Service: входные DTO с правилами Bean Validation и выходные DTO.
 * Выходные DTO сериализуемы, так как страницы биржи кэшируются в Redis.
 */
public final class OrderDtos {
    private OrderDtos() {
    }

    public record Money(@NotNull @PositiveOrZero BigDecimal amount, String currency) implements Serializable {
        public Money {
            if (currency == null) currency = "RUB";
        }
    }

    public record CargoDto(
            @NotBlank(message = "укажите наименование груза") @Size(max = 200) String name,
            @NotNull CargoType cargoType,
            @NotNull @Positive(message = "вес должен быть больше нуля") BigDecimal weightKg,
            @Positive BigDecimal volumeM3,
            @Size(max = 60) String packaging) implements Serializable {
    }

    public record RoutePointRequest(
            @NotNull PointType type,
            @NotBlank(message = "укажите город") @Size(max = 100) String city,
            @Size(max = 300) String address,
            @DecimalMin("-90") @DecimalMax("90") Double lat,
            @DecimalMin("-180") @DecimalMax("180") Double lon,
            @NotNull Instant plannedAt) {
    }

    public record RoutePointDto(int seq, PointType type, String city, String address, Double lat, Double lon,
                                Instant plannedAt) implements Serializable {
    }

    public record CreateOrderRequest(
            @NotEmpty(message = "добавьте хотя бы один груз") @Valid List<CargoDto> cargo,
            @NotNull @Size(min = 2, message = "маршрут — не менее двух пунктов") @Valid List<RoutePointRequest> route,
            @NotNull Instant loadingDate,
            @NotNull Instant deliveryDate,
            @NotNull @Valid Money price,
            @Size(max = 1000) String comment) {
    }

    public record CancelRequest(@Size(max = 500) String reason) {
    }

    public record OrderResponse(UUID id, String number, OrderStatus status, UUID shipperCompanyId,
                                String shipperCompanyName, List<CargoDto> cargo, List<RoutePointDto> route,
                                Instant loadingDate, Instant deliveryDate, Money price, String comment,
                                int offersCount, UUID acceptedOfferId, UUID tripId, String cancelReason,
                                Instant createdAt, Instant updatedAt) implements Serializable {
    }

    public record CreateOfferRequest(@NotNull(message = "выберите транспортное средство") UUID vehicleId,
                                     @NotNull @Valid Money proposedPrice,
                                     @Size(max = 1000) String comment) {
    }

    /** Краткие сведения о заявке в списке «Мои отклики». */
    public record OrderBrief(String number, String fromCity, String toCity, Instant loadingDate, OrderStatus status,
                             String shipperCompanyName, UUID tripId) {
    }

    public record OfferResponse(UUID id, UUID orderId, UUID carrierCompanyId, String carrierCompanyName,
                                UUID vehicleId, String vehiclePlate, String vehicleModel, Money proposedPrice,
                                String comment, OfferStatus status, Instant createdAt, OrderBrief order) {
    }
}
