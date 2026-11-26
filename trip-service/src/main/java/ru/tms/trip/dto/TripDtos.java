package ru.tms.trip.dto;

import jakarta.validation.constraints.*;
import ru.tms.trip.domain.TripStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class TripDtos {
    private TripDtos() {
    }

    public record Money(BigDecimal amount, String currency) {
    }

    public record ChangeStatusRequest(@NotNull TripStatus status, @Size(max = 500) String comment) {
    }

    public record CheckpointRequest(@NotNull @DecimalMin("-90") @DecimalMax("90") Double lat,
                                    @NotNull @DecimalMin("-180") @DecimalMax("180") Double lon,
                                    @Size(max = 300) String note) {
    }

    public record CheckpointResponse(double lat, double lon, String note, Instant recordedAt) {
    }

    public record HistoryItem(TripStatus fromStatus, TripStatus toStatus, String actorName, String comment, Instant changedAt) {
    }

    public record TripResponse(UUID id, UUID orderId, String orderNumber, UUID shipperCompanyId, String shipperCompanyName,
                               UUID carrierCompanyId, String carrierCompanyName, UUID vehicleId, String vehiclePlate,
                               String vehicleModel, String fromCity, String toCity, String cargoSummary, Money price,
                               TripStatus status, boolean waybillSigned, Instant plannedStart, Instant plannedEnd,
                               Instant createdAt, Instant updatedAt, CheckpointResponse lastCheckpoint,
                               List<TripStatus> allowedTransitions, List<HistoryItem> history) {
    }

    /** Команда шага 2 саги назначения перевозчика (от Order Service). */
    public record CreateTripCommand(@NotNull UUID orderId, @NotNull UUID offerId, @NotBlank String orderNumber,
                                    @NotNull UUID shipperCompanyId, @NotBlank String shipperCompanyName,
                                    @NotNull UUID carrierCompanyId, @NotBlank String carrierCompanyName,
                                    @NotNull UUID vehicleId, @NotBlank String vehiclePlate, @NotBlank String vehicleModel,
                                    @NotBlank String fromCity, @NotBlank String toCity, String cargoSummary,
                                    @NotNull BigDecimal price, @NotNull Instant plannedStart, @NotNull Instant plannedEnd) {
    }

    public record TripRef(UUID id, TripStatus status) {
    }
}
