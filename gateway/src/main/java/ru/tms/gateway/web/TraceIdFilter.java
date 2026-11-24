package ru.tms.gateway.web;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.util.UUID;

/** Присваивает запросу сквозной идентификатор X-Trace-Id (наблюдаемость) и возвращает его клиенту. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter implements WebFilter {
    public static final String ATTR = "tms.traceId";
    public static final String HEADER = "X-Trace-Id";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String traceId = UUID.randomUUID().toString().substring(0, 8);
        exchange.getAttributes().put(ATTR, traceId);
        exchange.getResponse().getHeaders().set(HEADER, traceId);
        return chain.filter(exchange);
    }
}
