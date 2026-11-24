package ru.tms.gateway.web;

import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

/** Ответы шлюза об ошибках в формате Problem Details (RFC 9457). */
public final class Problems {
    private Problems() {
    }

    public static String json(HttpStatus status, String code, String title, String detail, String instance, String traceId) {
        return "{\"type\":\"https://tms.example/problems/" + code.toLowerCase().replace('_', '-') + "\","
                + "\"title\":\"" + title + "\",\"status\":" + status.value() + ",\"detail\":\"" + detail + "\","
                + "\"instance\":\"" + instance + "\",\"code\":\"" + code + "\",\"traceId\":\"" + traceId + "\"}";
    }

    public static Mono<Void> write(ServerWebExchange exchange, HttpStatus status, String code, String title, String detail) {
        var response = exchange.getResponse();
        if (response.isCommitted()) {
            return Mono.empty();
        }
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        String traceId = String.valueOf(exchange.getAttributes().getOrDefault(TraceIdFilter.ATTR, ""));
        byte[] bytes = json(status, code, title, detail, exchange.getRequest().getPath().value(), traceId)
                .getBytes(StandardCharsets.UTF_8);
        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }
}
