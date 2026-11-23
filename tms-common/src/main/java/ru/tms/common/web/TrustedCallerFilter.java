package ru.tms.common.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import ru.tms.common.TmsProperties;
import ru.tms.common.security.TmsHeaders;

import java.io.IOException;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Сервис принимает внешние запросы (/api/**) только от API Gateway, а служебные (/internal/**) —
 * только от других сервисов. Проверка выполняется по общему секрету в заголовке.
 * Дополнительно фильтр помещает сквозной идентификатор запроса в MDC для журналирования.
 */
public class TrustedCallerFilter extends OncePerRequestFilter {
    private final TmsProperties props;

    public TrustedCallerFilter(TmsProperties props) {
        this.props = props;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String traceId = request.getHeader(TmsHeaders.TRACE_ID);
        MDC.put("traceId", traceId != null ? traceId : UUID.randomUUID().toString().substring(0, 8));
        try {
            String path = request.getRequestURI();
            boolean allowed;
            if (path.startsWith("/api/")) {
                allowed = matches(request.getHeader(TmsHeaders.GATEWAY_SECRET), props.gatewaySecret());
            } else if (path.startsWith("/internal/")) {
                allowed = matches(request.getHeader(TmsHeaders.INTERNAL_TOKEN), props.internalToken());
            } else {
                allowed = true; // /actuator/health, /v3/api-docs, /swagger-ui, /.well-known
            }
            if (!allowed) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
                response.setCharacterEncoding("UTF-8");
                response.getWriter().write("{\"title\":\"Доступ запрещён\",\"status\":403,\"code\":\"FORBIDDEN\","
                        + "\"detail\":\"Прямой доступ к сервису в обход API Gateway запрещён\"}");
                return;
            }
            chain.doFilter(request, response);
        } finally {
            MDC.remove("traceId");
        }
    }

    private static boolean matches(String actual, String expected) {
        return actual != null && MessageDigest.isEqual(
                actual.getBytes(StandardCharsets.UTF_8), expected.getBytes(StandardCharsets.UTF_8));
    }
}
