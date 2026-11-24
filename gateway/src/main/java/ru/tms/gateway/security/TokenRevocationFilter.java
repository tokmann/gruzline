package ru.tms.gateway.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import ru.tms.gateway.web.Problems;

/** Отклоняет токены, отозванные при выходе пользователя (идентификаторы jti хранятся в Redis). */
@Component
public class TokenRevocationFilter implements WebFilter {
    private static final Logger log = LoggerFactory.getLogger(TokenRevocationFilter.class);
    private static final String PREFIX = "auth:revoked:";
    private final ReactiveStringRedisTemplate redis;

    public TokenRevocationFilter(ReactiveStringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        return ReactiveSecurityContextHolder.getContext()
                .map(SecurityContext::getAuthentication)
                .filter(JwtAuthenticationToken.class::isInstance)
                .cast(JwtAuthenticationToken.class)
                .flatMap(auth -> redis.hasKey(PREFIX + auth.getToken().getId()))
                .onErrorResume(e -> {
                    log.warn("Redis недоступен, проверка отзыва токена пропущена: {}", e.getMessage());
                    return Mono.just(false);
                })
                .defaultIfEmpty(false)
                .flatMap(revoked -> revoked
                        ? Problems.write(exchange, HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Требуется аутентификация",
                        "Токен отозван, выполните вход повторно")
                        : chain.filter(exchange));
    }
}
