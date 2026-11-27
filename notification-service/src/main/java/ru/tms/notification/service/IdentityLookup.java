package ru.tms.notification.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import ru.tms.common.TmsProperties;
import ru.tms.common.security.TmsHeaders;

import java.util.List;
import java.util.UUID;

/** Получатели уведомлений: пользователи компании или роли (служебный API Identity Service). */
@Component
public class IdentityLookup {
    public record Recipient(UUID id, String email, String fullName, String role, UUID companyId, boolean active) {
    }

    private final RestClient http;

    public IdentityLookup(RestClient.Builder builder, TmsProperties props, @Value("${tms.services.identity}") String identityUrl) {
        this.http = builder.baseUrl(identityUrl).defaultHeader(TmsHeaders.INTERNAL_TOKEN, props.internalToken()).build();
    }

    public List<Recipient> byCompany(UUID companyId) {
        if (companyId == null) {
            return List.of();
        }
        return http.get().uri(u -> u.path("/internal/users").queryParam("companyId", companyId).build())
                .retrieve().body(new ParameterizedTypeReference<>() {
                });
    }

    public List<Recipient> byRole(String role) {
        return http.get().uri(u -> u.path("/internal/users").queryParam("role", role).build())
                .retrieve().body(new ParameterizedTypeReference<>() {
                });
    }
}
