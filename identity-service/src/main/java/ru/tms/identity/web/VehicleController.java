package ru.tms.identity.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.tms.common.security.UserContext;
import ru.tms.identity.dto.IdentityDtos.*;
import ru.tms.identity.service.VehicleService;

import java.net.URI;
import java.util.List;

@Tag(name = "Автопарк")
@RestController
@RequestMapping("/api/vehicles")
public class VehicleController {
    private final VehicleService vehicles;

    public VehicleController(VehicleService vehicles) {
        this.vehicles = vehicles;
    }

    @Operation(summary = "Транспортные средства компании-перевозчика")
    @GetMapping
    public List<VehicleResponse> list(UserContext ctx) {
        return vehicles.myVehicles(ctx);
    }

    @Operation(summary = "Добавить транспортное средство")
    @PostMapping
    public ResponseEntity<VehicleResponse> add(@Valid @RequestBody VehicleRequest req, UserContext ctx) {
        VehicleResponse created = vehicles.add(req, ctx);
        return ResponseEntity.status(HttpStatus.CREATED).location(URI.create("/api/vehicles/" + created.id())).body(created);
    }
}
