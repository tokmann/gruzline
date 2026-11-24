package ru.tms.gateway.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.security.web.server.authorization.ServerAccessDeniedHandler;
import reactor.core.publisher.Mono;
import ru.tms.gateway.GatewayProperties;
import ru.tms.gateway.web.Problems;

import java.util.List;

/**
 * Аутентификация (проверка подписи и срока JWT, алгоритм RS256) и грубая авторизация по ролям (RBAC).
 * Проверку владения объектом выполняют сами сервисы.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {
    public static final String ISSUER = "tms-identity";
    public static final String AUDIENCE = "tms";

    @Bean
    public SecurityWebFilterChain securityChain(ServerHttpSecurity http, TokenRevocationFilter revocationFilter) {
        ServerAuthenticationEntryPoint entryPoint = (exchange, ex) -> Problems.write(exchange, HttpStatus.UNAUTHORIZED,
                "UNAUTHENTICATED", "Требуется аутентификация", "Отсутствует, недействителен или просрочен токен доступа");
        ServerAccessDeniedHandler deniedHandler = (exchange, ex) -> Problems.write(exchange, HttpStatus.FORBIDDEN,
                "FORBIDDEN", "Доступ запрещён", "Операция недоступна для вашей роли");
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .logout(ServerHttpSecurity.LogoutSpec::disable)
                .authorizeExchange(ex -> ex
                        .pathMatchers(HttpMethod.OPTIONS).permitAll()
                        .pathMatchers("/api/auth/login", "/api/auth/register").permitAll()
                        .pathMatchers("/actuator/health/**", "/actuator/health", "/fallback/**").permitAll()
                        // грузовладелец
                        .pathMatchers(HttpMethod.POST, "/api/orders", "/api/orders/*/publish", "/api/orders/*/cancel",
                                "/api/offers/*/accept").hasRole("SHIPPER")
                        // перевозчик
                        .pathMatchers(HttpMethod.POST, "/api/orders/*/offers", "/api/trips/*/checkpoints").hasRole("CARRIER")
                        .pathMatchers("/api/market/**", "/api/offers/my", "/api/vehicles/**").hasRole("CARRIER")
                        // диспетчер
                        .pathMatchers(HttpMethod.POST, "/api/documents/*/sign").hasRole("DISPATCHER")
                        // администратор
                        .pathMatchers("/api/users/me").authenticated()
                        .pathMatchers("/api/users", "/api/users/**").hasRole("ADMIN")
                        .pathMatchers("/api/**").authenticated()
                        .anyExchange().denyAll())
                .oauth2ResourceServer(o -> o
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(roleConverter()))
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(deniedHandler))
                .exceptionHandling(e -> e.authenticationEntryPoint(entryPoint).accessDeniedHandler(deniedHandler))
                .addFilterAfter(revocationFilter, SecurityWebFiltersOrder.AUTHENTICATION)
                .build();
    }

    /** Декодер JWT: подпись проверяется по JWKS Identity Service, дополнительно — издатель и аудитория. */
    @Bean
    public ReactiveJwtDecoder jwtDecoder(GatewayProperties props) {
        NimbusReactiveJwtDecoder decoder = NimbusReactiveJwtDecoder.withJwkSetUri(props.jwksUri()).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(ISSUER),
                jwt -> jwt.getAudience() != null && jwt.getAudience().contains(AUDIENCE)
                        ? OAuth2TokenValidatorResult.success()
                        : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "неверная аудитория", null))));
        return decoder;
    }

    /** Роль из утверждения role превращается в полномочие ROLE_*. */
    private Converter<Jwt, Mono<AbstractAuthenticationToken>> roleConverter() {
        return jwt -> Mono.just(new JwtAuthenticationToken(jwt,
                List.of(new SimpleGrantedAuthority("ROLE_" + jwt.getClaimAsString("role"))), jwt.getSubject()));
    }
}
