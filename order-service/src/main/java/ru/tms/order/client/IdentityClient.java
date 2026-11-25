package ru.tms.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import ru.tms.order.client.ClientDtos.CompanyInfo;
import ru.tms.order.client.ClientDtos.VehicleInfo;

import java.util.UUID;

/** Фасад служебного API Identity Service: сведения о компаниях и транспортных средствах. */
@FeignClient(name = "identity", url = "${tms.services.identity}")
public interface IdentityClient {

    @GetMapping("/internal/vehicles/{id}")
    VehicleInfo vehicle(@PathVariable("id") UUID id);

    @GetMapping("/internal/companies/{id}")
    CompanyInfo company(@PathVariable("id") UUID id);
}
