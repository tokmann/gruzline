package ru.tms.common.outbox;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

/** Публикация доменного события: запись в outbox в той же транзакции, что и изменение агрегата. */
@Component
public class OutboxService {
    private final OutboxRepository repository;
    private final ObjectMapper objectMapper;

    public OutboxService(OutboxRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    /** MANDATORY: вызов вне транзакции — ошибка программиста, событие не должно потеряться. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(UUID aggregateId, String eventType, Object payload) {
        repository.save(new OutboxEvent(aggregateId, eventType, objectMapper.writeValueAsString(payload)));
    }
}
