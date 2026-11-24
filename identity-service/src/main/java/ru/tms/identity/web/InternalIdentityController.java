package ru.tms.identity.web;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.web.bind.annotation.*;
import ru.tms.common.security.Role;
import ru.tms.identity.dto.IdentityDtos.*;
import ru.tms.identity.service.UserService;
import ru.tms.identity.service.VehicleService;

import java.util.List;
import java.util.UUID;

/** Служебные ресурсы для других сервисов; через API Gateway недоступны. */
@Hidden
@RestController
@RequestMapping("/internal")
public class InternalIdentityController {
    private final VehicleService vehicles;
    private final UserService users;

    public InternalIdentityController(VehicleService vehicles, UserService users) {
        this.vehicles = vehicles;
        this.users = users;
    }

    @GetMapping("/vehicles/{id}")
    public InternalVehicle vehicle(@PathVariable UUID id) {
        return vehicles.internal(id);
    }

    @GetMapping("/companies/{id}")
    public CompanyResponse company(@PathVariable UUID id) {
        return users.company(id);
    }

    @GetMapping("/users")
    public List<InternalUser> users(@RequestParam(required = false) UUID companyId, @RequestParam(required = false) Role role) {
        return users.find(companyId, role);
    }
}
