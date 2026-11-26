package ru.tms.trip.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.tms.common.events.EventEnvelope;
import ru.tms.common.events.InboxGuard;

import java.util.UUID;

/** Событие DocumentSigned снимает сторожевое условие [ТрН подписана] для перехода LOADING → IN_TRANSIT. */
@Service
public class DocumentEventHandler {
    private final InboxGuard inbox;
    private final TripService trips;

    public DocumentEventHandler(InboxGuard inbox, TripService trips) {
        this.inbox = inbox;
        this.trips = trips;
    }

    @Transactional
    public void handle(EventEnvelope event) {
        if (!inbox.firstDelivery(event.eventId()) || !"DocumentSigned".equals(event.type())) {
            return;
        }
        if ("WAYBILL".equals(event.payload().get("type").asString())) {
            trips.markWaybillSigned(UUID.fromString(event.payload().get("tripId").asString()));
        }
    }
}
