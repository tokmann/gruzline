package ru.tms.common.security;

import ru.tms.common.error.ApiException;
import ru.tms.common.error.ErrorCode;

import java.util.Arrays;
import java.util.UUID;

/**
 * Контекст текущего пользователя, сформированный из проверенных шлюзом заголовков.
 * Передаётся в методы контроллеров как обычный параметр.
 */
public record UserContext(UUID userId, UUID companyId, Role role, String userName, String tokenId,
                          long tokenExpiresAt, String traceId) {

    public boolean hasRole(Role... roles) {
        return Arrays.asList(roles).contains(role);
    }

    public void requireRole(Role... roles) {
        if (!hasRole(roles)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Операция недоступна для роли " + role);
        }
    }

    /** Проверка владения объектом: объект принадлежит компании пользователя. */
    public void requireCompany(UUID ownerCompanyId) {
        if (companyId == null || !companyId.equals(ownerCompanyId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Объект принадлежит другой компании");
        }
    }
}
