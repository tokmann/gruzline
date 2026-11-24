package ru.tms.identity.service;

import org.springframework.stereotype.Component;
import ru.tms.identity.domain.Company;
import ru.tms.identity.domain.User;
import ru.tms.identity.domain.Vehicle;
import ru.tms.identity.dto.IdentityDtos.*;

@Component
public class IdentityMapper {

    public CompanyResponse company(Company c) {
        return c == null ? null : new CompanyResponse(c.getId(), c.getName(), c.getInn(), c.getType(), c.getAddress());
    }

    public UserResponse user(User u, Company c) {
        return new UserResponse(u.getId(), u.getEmail(), u.getFullName(), u.getPhone(), u.getRole(), u.isActive(),
                u.getCreatedAt(), company(c));
    }

    public VehicleResponse vehicle(Vehicle v) {
        return new VehicleResponse(v.getId(), v.getPlateNumber(), v.getModel(), v.getBodyType(), v.getCapacityKg(),
                v.getVolumeM3(), v.isActive());
    }

    public InternalVehicle internalVehicle(Vehicle v) {
        return new InternalVehicle(v.getId(), v.getCompanyId(), v.getPlateNumber(), v.getModel(), v.getBodyType(),
                v.getCapacityKg(), v.isActive());
    }

    public InternalUser internalUser(User u) {
        return new InternalUser(u.getId(), u.getEmail(), u.getFullName(), u.getRole(), u.getCompanyId(), u.isActive());
    }
}
