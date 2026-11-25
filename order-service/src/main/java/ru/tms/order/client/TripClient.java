package ru.tms.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import ru.tms.order.client.ClientDtos.CreateTripCommand;
import ru.tms.order.client.ClientDtos.TripRef;

import java.util.UUID;

/** Фасад служебного API Trip Service (декларативный HTTP-клиент OpenFeign). */
@FeignClient(name = "trip", url = "${tms.services.trip}")
public interface TripClient {

    @PostMapping("/internal/trips")
    TripRef createTrip(@RequestBody CreateTripCommand command);

    @PostMapping("/internal/trips/{id}/cancel")
    void cancelTrip(@PathVariable("id") UUID tripId);
}
