package ru.tms.common.events;

import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.UUID;

/** Конверт доменного события, который OutboxRelay отправляет подписчикам (POST /internal/events). */
public record EventEnvelope(UUID eventId, String type, UUID aggregateId, Instant occurredAt, JsonNode payload) {
}
