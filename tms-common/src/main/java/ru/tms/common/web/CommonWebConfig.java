package ru.tms.common.web;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import ru.tms.common.TmsProperties;

import java.util.List;

/** Общая веб-конфигурация, которую получает каждый сервис, подключивший tms-common. */
@Configuration
@EnableScheduling
@EnableConfigurationProperties(TmsProperties.class)
public class CommonWebConfig implements WebMvcConfigurer {

    @Bean
    public FilterRegistrationBean<TrustedCallerFilter> trustedCallerFilter(TmsProperties props) {
        FilterRegistrationBean<TrustedCallerFilter> reg = new FilterRegistrationBean<>(new TrustedCallerFilter(props));
        reg.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return reg;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new UserContextArgumentResolver());
    }
}
