package ru.tms.common.events;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Идемпотентный приём событий: обработка выполняется только при первой доставке. */
@Component
public class InboxGuard {
    private final ProcessedEventRepository repository;

    public InboxGuard(ProcessedEventRepository repository) {
        this.repository = repository;
    }

    /** Вызывается в транзакции обработчика: отметка и изменения фиксируются атомарно. */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean firstDelivery(UUID eventId) {
        return repository.insertIfAbsent(eventId) == 1;
    }
}
