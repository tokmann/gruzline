package ru.tms.identity.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.tms.identity.domain.Vehicle;

import java.util.List;
import java.util.UUID;

public interface VehicleRepository extends JpaRepository<Vehicle, UUID> {
    List<Vehicle> findByCompanyIdOrderByPlateNumber(UUID companyId);

    boolean existsByPlateNumberIgnoreCase(String plateNumber);
}
