package ru.tms.gateway.filter;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import ru.tms.gateway.GatewayProperties;
import ru.tms.gateway.web.TraceIdFilter;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

/**
 * Передаёт в микросервис проверенные атрибуты пользователя из JWT и секрет шлюза.
 * Одноимённые заголовки, пришедшие от клиента, удаляются, чтобы их нельзя было подделать.
 */
@Component
public class UserContextRelayFilter implements GlobalFilter, Ordered {
    static final List<String> PROTECTED = List.of("X-User-Id", "X-Company-Id", "X-Role", "X-User-Name", "X-Token-Id",
            "X-Token-Exp", "X-Trace-Id", "X-Gateway-Secret", "X-Internal-Token");

    private final GatewayProperties props;

    public UserContextRelayFilter(GatewayProperties props) {
        this.props = props;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return ReactiveSecurityContextHolder.getContext()
                .map(SecurityContext::getAuthentication)
                .filter(JwtAuthenticationToken.class::isInstance)
                .map(a -> Optional.of(((JwtAuthenticationToken) a).getToken()))
                .defaultIfEmpty(Optional.empty())
                .flatMap(jwt -> chain.filter(exchange.mutate()
                        .request(r -> r.headers(h -> apply(h, jwt.orElse(null),
                                String.valueOf(exchange.getAttributes().get(TraceIdFilter.ATTR)), props.gatewaySecret())))
                        .build()));
    }

    /** Общая логика формирования заголовков — используется и при агрегации запросов (API Composition). */
    public static void apply(HttpHeaders h, Jwt jwt, String traceId, String gatewaySecret) {
        PROTECTED.forEach(h::remove);
        h.set("X-Gateway-Secret", gatewaySecret);
        h.set("X-Trace-Id", traceId);
        if (jwt != null) {
            h.set("X-User-Id", jwt.getSubject());
            h.set("X-Role", jwt.getClaimAsString("role"));
            String companyId = jwt.getClaimAsString("companyId");
            if (companyId != null) {
                h.set("X-Company-Id", companyId);
            }
            String name = jwt.getClaimAsString("name");
            if (name != null) {
                h.set("X-User-Name", URLEncoder.encode(name, StandardCharsets.UTF_8));
            }
            h.set("X-Token-Id", jwt.getId());
            if (jwt.getExpiresAt() != null) {
                h.set("X-Token-Exp", String.valueOf(jwt.getExpiresAt().getEpochSecond()));
            }
        }
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 100;
    }
}
