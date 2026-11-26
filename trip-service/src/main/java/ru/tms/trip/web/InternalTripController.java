package ru.tms.trip.web;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.tms.common.events.EventEnvelope;
import ru.tms.trip.domain.Trip;
import ru.tms.trip.dto.TripDtos.CreateTripCommand;
import ru.tms.trip.dto.TripDtos.TripRef;
import ru.tms.trip.service.DocumentEventHandler;
import ru.tms.trip.service.TripService;

import java.util.UUID;

/** Служебные ресурсы: шаги саги назначения и приём событий. Через API Gateway недоступны. */
@Hidden
@RestController
@RequestMapping("/internal")
public class InternalTripController {
    private final TripService trips;
    private final DocumentEventHandler documentEvents;

    public InternalTripController(TripService trips, DocumentEventHandler documentEvents) {
        this.trips = trips;
        this.documentEvents = documentEvents;
    }

    @PostMapping("/trips")
    public ResponseEntity<TripRef> create(@Valid @RequestBody CreateTripCommand command) {
        Trip trip = trips.createForSaga(command);
        return ResponseEntity.status(HttpStatus.CREATED).body(new TripRef(trip.getId(), trip.getStatus()));
    }

    @PostMapping("/trips/{id}/cancel")
    public TripRef cancel(@PathVariable UUID id) {
        Trip trip = trips.cancelForSaga(id);
        return new TripRef(trip.getId(), trip.getStatus());
    }

    @PostMapping("/events")
    public ResponseEntity<Void> event(@RequestBody EventEnvelope event) {
        documentEvents.handle(event);
        return ResponseEntity.accepted().build();
    }
}
