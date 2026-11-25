package ru.tms.order.client;

import feign.RequestInterceptor;
import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.tms.common.TmsProperties;
import ru.tms.common.security.TmsHeaders;

/** Все служебные вызовы подписываются внутренним токеном и несут сквозной идентификатор запроса. */
@Configuration
public class FeignConfig {

    @Bean
    public RequestInterceptor internalTokenInterceptor(TmsProperties props) {
        return template -> {
            template.header(TmsHeaders.INTERNAL_TOKEN, props.internalToken());
            String traceId = MDC.get("traceId");
            if (traceId != null) {
                template.header(TmsHeaders.TRACE_ID, traceId);
            }
        };
    }
}
