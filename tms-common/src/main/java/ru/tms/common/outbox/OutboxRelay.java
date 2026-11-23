package ru.tms.common.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;
import ru.tms.common.TmsProperties;
import ru.tms.common.events.EventEnvelope;
import ru.tms.common.security.TmsHeaders;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Фоновый процесс доставки событий из outbox подписчикам по HTTP с повторами.
 * Гарантия доставки — «хотя бы один раз»; получатели обрабатывают события идемпотентно.
 */
@Component
public class OutboxRelay {
    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxRepository repository;
    private final TransactionTemplate tx;
    private final TmsProperties props;
    private final ObjectMapper objectMapper;
    private final RestClient http;

    public OutboxRelay(OutboxRepository repository, TransactionTemplate tx, TmsProperties props,
                       ObjectMapper objectMapper, RestClient.Builder builder) {
        this.repository = repository;
        this.tx = tx;
        this.props = props;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.http = builder.requestFactory(factory).build();
    }

    @Scheduled(fixedDelayString = "${tms.events.relay-interval-ms:1000}", initialDelay = 3000)
    public void relay() {
        if (!props.events().relayEnabled()) {
            return;
        }
        tx.executeWithoutResult(status -> {
            for (OutboxEvent event : repository.lockPending(props.events().batchSize())) {
                deliver(event);
            }
        });
    }

    private void deliver(OutboxEvent event) {
        List<String> targets = new ArrayList<>(props.events().subscribers().getOrDefault(event.getEventType(), List.of()));
        targets.addAll(props.events().subscribers().getOrDefault("all", List.of()));
        EventEnvelope envelope = new EventEnvelope(event.getId(), event.getEventType(), event.getAggregateId(),
                event.getCreatedAt(), objectMapper.readTree(event.getPayload()));
        try {
            for (String base : targets) {
                http.post().uri(base + "/internal/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(TmsHeaders.INTERNAL_TOKEN, props.internalToken())
                        .body(envelope)
                        .retrieve()
                        .toBodilessEntity();
            }
            event.markProcessed();
            log.info("событие {} ({}) доставлено: {}", event.getEventType(), event.getId(), targets);
        } catch (Exception e) {
            event.markFailed(e.getMessage());
            log.warn("событие {} не доставлено (попытка {}): {}", event.getEventType(), event.getAttempts(), e.getMessage());
        }
    }
}
