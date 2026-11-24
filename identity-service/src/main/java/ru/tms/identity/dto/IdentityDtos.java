package ru.tms.identity.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import ru.tms.common.security.Role;
import ru.tms.identity.domain.BodyType;
import ru.tms.identity.domain.CompanyType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** DTO внешнего и служебного API Identity Service (слой View паттерна MVC). */
public final class IdentityDtos {
    private IdentityDtos() {
    }

    public record CompanyRequest(
            @NotBlank(message = "укажите название компании") @Size(max = 200) String name,
            @NotBlank @Pattern(regexp = "\\d{10}|\\d{12}", message = "ИНН — 10 или 12 цифр") String inn,
            @Size(max = 300) String address) {
    }

    public record RegisterRequest(
            @NotBlank @Email(message = "некорректный e-mail") String email,
            @NotBlank @Size(min = 8, message = "пароль — не менее 8 символов") String password,
            @NotBlank(message = "укажите ФИО") @Size(max = 200) String fullName,
            @Size(max = 20) String phone,
            @NotNull(message = "укажите роль") Role role,
            @Valid CompanyRequest company) {
    }

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {
    }

    public record CompanyResponse(UUID id, String name, String inn, CompanyType type, String address) {
    }

    public record UserResponse(UUID id, String email, String fullName, String phone, Role role, boolean active,
                               Instant createdAt, CompanyResponse company) {
    }

    public record AuthResponse(String token, Instant expiresAt, UserResponse user) {
    }

    public record UpdateUserRequest(@NotNull Boolean active) {
    }

    public record VehicleRequest(
            @NotBlank @Size(max = 12) String plateNumber,
            @NotBlank @Size(max = 100) String model,
            @NotNull BodyType bodyType,
            @Positive(message = "грузоподъёмность должна быть больше нуля") int capacityKg,
            @NotNull @Positive BigDecimal volumeM3) {
    }

    public record VehicleResponse(UUID id, String plateNumber, String model, BodyType bodyType, int capacityKg,
                                  BigDecimal volumeM3, boolean active) {
    }

    /** Служебные представления для других сервисов (/internal/**). */
    public record InternalVehicle(UUID id, UUID companyId, String plateNumber, String model, BodyType bodyType,
                                  int capacityKg, boolean active) {
    }

    public record InternalUser(UUID id, String email, String fullName, Role role, UUID companyId, boolean active) {
    }
}
