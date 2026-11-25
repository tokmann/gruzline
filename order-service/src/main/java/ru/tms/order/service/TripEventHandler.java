package ru.tms.order.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.tms.common.events.EventEnvelope;
import ru.tms.common.events.InboxGuard;
import ru.tms.order.repository.OrderRepository;

import java.util.UUID;

/** Обработка событий Trip Service: статус заявки следует за статусом рейса. */
@Service
public class TripEventHandler {
    private static final Logger log = LoggerFactory.getLogger(TripEventHandler.class);
    private final InboxGuard inbox;
    private final OrderRepository orders;

    public TripEventHandler(InboxGuard inbox, OrderRepository orders) {
        this.inbox = inbox;
        this.orders = orders;
    }

    @Transactional
    public void handle(EventEnvelope event) {
        if (!inbox.firstDelivery(event.eventId())) {
            log.info("событие {} уже обработано — пропуск", event.eventId());
            return;
        }
        if (!"TripStatusChanged".equals(event.type())) {
            return;
        }
        UUID orderId = UUID.fromString(event.payload().get("orderId").asString());
        String status = event.payload().get("status").asString();
        orders.findById(orderId).ifPresent(order -> {
            if (order.applyTripStatus(status)) {
                log.info("заявка {} → {} по событию рейса ({})", order.getNumber(), order.getStatus(), status);
            }
        });
    }
}
