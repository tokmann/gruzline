package ru.tms.order.web;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import ru.tms.common.events.EventEnvelope;
import ru.tms.order.service.TripEventHandler;

/** Приём доменных событий других сервисов (доставляются их OutboxRelay). */
@Hidden
@RestController
public class InternalEventController {
    private final TripEventHandler handler;

    public InternalEventController(TripEventHandler handler) {
        this.handler = handler;
    }

    @PostMapping("/internal/events")
    public ResponseEntity<Void> receive(@RequestBody EventEnvelope event) {
        handler.handle(event);
        return ResponseEntity.accepted().build();
    }
}
