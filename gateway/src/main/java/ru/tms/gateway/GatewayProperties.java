package ru.tms.gateway;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param gatewaySecret секрет, по которому сервисы узнают запросы от шлюза
 * @param jwksUri       адрес набора открытых ключей Identity Service
 * @param services      адреса сервисов для агрегации (API Composition)
 */
@ConfigurationProperties(prefix = "tms")
public record GatewayProperties(String gatewaySecret, String jwksUri, Services services) {
    public record Services(String order, String trip, String document) {
    }
}
