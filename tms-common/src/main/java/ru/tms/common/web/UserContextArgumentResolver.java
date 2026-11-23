package ru.tms.common.web;

import org.slf4j.MDC;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import ru.tms.common.error.ApiException;
import ru.tms.common.error.ErrorCode;
import ru.tms.common.security.Role;
import ru.tms.common.security.TmsHeaders;
import ru.tms.common.security.UserContext;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Формирует UserContext из заголовков X-User-*, добавленных API Gateway. */
public class UserContextArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return UserContext.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mav,
                                  NativeWebRequest request, WebDataBinderFactory binderFactory) {
        String userId = request.getHeader(TmsHeaders.USER_ID);
        String role = request.getHeader(TmsHeaders.ROLE);
        if (userId == null || role == null) {
            throw new ApiException(ErrorCode.UNAUTHENTICATED, "Нет данных о пользователе");
        }
        String companyId = request.getHeader(TmsHeaders.COMPANY_ID);
        String name = request.getHeader(TmsHeaders.USER_NAME);
        String exp = request.getHeader(TmsHeaders.TOKEN_EXP);
        return new UserContext(
                UUID.fromString(userId),
                companyId == null || companyId.isBlank() ? null : UUID.fromString(companyId),
                Role.valueOf(role),
                name == null ? null : URLDecoder.decode(name, StandardCharsets.UTF_8),
                request.getHeader(TmsHeaders.TOKEN_ID),
                exp == null ? 0 : Long.parseLong(exp),
                MDC.get("traceId"));
    }
}
