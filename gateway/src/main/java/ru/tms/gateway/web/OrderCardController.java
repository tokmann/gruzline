package ru.tms.gateway.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import ru.tms.gateway.GatewayProperties;
import ru.tms.gateway.filter.UserContextRelayFilter;
import tools.jackson.databind.JsonNode;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Агрегация (паттерн API Composition): карточка заявки собирается из ответов трёх сервисов одним запросом клиента.
 * Заявка и рейс запрашиваются параллельно; документы — после получения идентификатора рейса.
 * Недоступность Trip или Document Service не ломает ответ: клиент получает карточку без блока и признак degraded.
 */
@RestController
public class OrderCardController {
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private final GatewayProperties props;
    private final WebClient http = WebClient.create();

    public OrderCardController(GatewayProperties props) {
        this.props = props;
    }

    @GetMapping("/api/composite/orders/{id}")
    public Mono<ResponseEntity<Object>> card(@PathVariable String id, ServerWebExchange exchange) {
        String traceId = String.valueOf(exchange.getAttributes().get(TraceIdFilter.ATTR));
        return ReactiveSecurityContextHolder.getContext()
                .map(SecurityContext::getAuthentication)
                .cast(JwtAuthenticationToken.class)
                .map(JwtAuthenticationToken::getToken)
                .flatMap(jwt -> compose(id, jwt, traceId));
    }

    private Mono<ResponseEntity<Object>> compose(String orderId, Jwt jwt, String traceId) {
        List<String> degraded = new ArrayList<>();
        Mono<JsonNode> order = get(props.services().order() + "/api/orders/" + orderId, jwt, traceId);
        Mono<Optional<JsonNode>> trip = get(props.services().trip() + "/api/trips/by-order/" + orderId, jwt, traceId)
                .map(Optional::of)
                .onErrorResume(WebClientResponseException.NotFound.class, e -> Mono.just(Optional.empty()))
                .onErrorResume(e -> {
                    degraded.add("trip");
                    return Mono.just(Optional.empty());
                });
        return Mono.zip(order, trip)
                .flatMap(t -> {
                    Optional<JsonNode> tripNode = t.getT2();
                    Mono<Optional<JsonNode>> docs = tripNode
                            .map(tr -> get(props.services().document() + "/api/trips/" + tr.get("id").asString() + "/documents", jwt, traceId)
                                    .map(Optional::of)
                                    .onErrorResume(e -> {
                                        degraded.add("documents");
                                        return Mono.just(Optional.empty());
                                    }))
                            .orElse(Mono.just(Optional.empty()));
                    return docs.map(d -> {
                        Map<String, Object> body = new LinkedHashMap<>();
                        body.put("order", t.getT1());
                        body.put("trip", tripNode.orElse(null));
                        body.put("documents", d.orElse(null));
                        body.put("degraded", degraded);
                        return ResponseEntity.ok((Object) body);
                    });
                })
                // ошибку чтения заявки (403, 404) передаём клиенту как есть
                .onErrorResume(WebClientResponseException.class, e -> Mono.just(
                        ResponseEntity.status(e.getStatusCode()).contentType(org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON)
                                .body(e.getResponseBodyAsString())))
                .onErrorResume(e -> Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                        .contentType(org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON)
                        .body(Problems.json(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", "Сервис временно недоступен",
                                "Order Service не отвечает", "/api/composite/orders/" + orderId, traceId))));
    }

    private Mono<JsonNode> get(String url, Jwt jwt, String traceId) {
        return http.get().uri(url)
                .headers(h -> UserContextRelayFilter.apply(h, jwt, traceId, props.gatewaySecret()))
                .retrieve()
                .bodyToMono(JsonNode.class)
                .timeout(TIMEOUT);
    }
}
