package ru.tms.common;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;
import java.util.Map;

/**
 * Общие настройки микросервисов (префикс tms.*).
 *
 * @param gatewaySecret  общий секрет, которым API Gateway подписывает проксируемые запросы
 * @param internalToken  токен для служебных вызовов между сервисами (/internal/**)
 * @param events         подписчики доменных событий: тип события (или "*") → базовые URL сервисов
 */
@ConfigurationProperties(prefix = "tms")
public record TmsProperties(String gatewaySecret, String internalToken, Events events) {

    public TmsProperties {
        if (gatewaySecret == null) gatewaySecret = "dev-gateway-secret";
        if (internalToken == null) internalToken = "dev-internal-token";
        if (events == null) events = new Events(Map.of(), true, 1000, 20);
    }

    public record Events(Map<String, List<String>> subscribers, Boolean relayEnabled, Integer relayIntervalMs, Integer batchSize) {
        public Events {
            if (subscribers == null) subscribers = Map.of();
            if (relayEnabled == null) relayEnabled = true;
            if (relayIntervalMs == null) relayIntervalMs = 1000;
            if (batchSize == null) batchSize = 20;
        }
    }
}
