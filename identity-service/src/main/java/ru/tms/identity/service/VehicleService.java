package ru.tms.identity.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.tms.common.error.ApiException;
import ru.tms.common.error.ErrorCode;
import ru.tms.common.security.Role;
import ru.tms.common.security.UserContext;
import ru.tms.identity.domain.Vehicle;
import ru.tms.identity.dto.IdentityDtos.*;
import ru.tms.identity.repository.VehicleRepository;

import java.util.List;
import java.util.UUID;

/** Автопарк компании-перевозчика. */
@Service
public class VehicleService {
    private final VehicleRepository vehicles;
    private final IdentityMapper mapper;

    public VehicleService(VehicleRepository vehicles, IdentityMapper mapper) {
        this.vehicles = vehicles;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<VehicleResponse> myVehicles(UserContext ctx) {
        ctx.requireRole(Role.CARRIER);
        return vehicles.findByCompanyIdOrderByPlateNumber(ctx.companyId()).stream().map(mapper::vehicle).toList();
    }

    @Transactional
    public VehicleResponse add(VehicleRequest req, UserContext ctx) {
        ctx.requireRole(Role.CARRIER);
        String plate = req.plateNumber().toUpperCase().replace(" ", "");
        if (vehicles.existsByPlateNumberIgnoreCase(plate)) {
            throw new ApiException(ErrorCode.CONFLICT, "ТС с госномером " + plate + " уже зарегистрировано");
        }
        return mapper.vehicle(vehicles.save(new Vehicle(ctx.companyId(), plate, req.model(), req.bodyType(),
                req.capacityKg(), req.volumeM3())));
    }

    @Transactional(readOnly = true)
    public InternalVehicle internal(UUID id) {
        return mapper.internalVehicle(vehicles.findById(id).orElseThrow(() -> ApiException.notFound("Транспортное средство")));
    }
}
