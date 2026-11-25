package ru.tms.order.client;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Команды и ответы служебного API других сервисов. */
public final class ClientDtos {
    private ClientDtos() {
    }

    public record CreateTripCommand(UUID orderId, UUID offerId, String orderNumber, UUID shipperCompanyId,
                                    String shipperCompanyName, UUID carrierCompanyId, String carrierCompanyName,
                                    UUID vehicleId, String vehiclePlate, String vehicleModel, String fromCity,
                                    String toCity, String cargoSummary, BigDecimal price, Instant plannedStart,
                                    Instant plannedEnd) {
    }

    public record TripRef(UUID id, String status) {
    }

    public record CreateWaybillCommand(UUID tripId, UUID offerId, String orderNumber, UUID shipperCompanyId,
                                       UUID carrierCompanyId) {
    }

    public record DocumentRef(UUID id, String number, String status) {
    }

    public record VehicleInfo(UUID id, UUID companyId, String plateNumber, String model, String bodyType,
                              int capacityKg, boolean active) {
    }

    public record CompanyInfo(UUID id, String name, String inn, String type) {
    }
}
