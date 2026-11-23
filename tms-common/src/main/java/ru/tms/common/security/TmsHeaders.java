package ru.tms.common.security;

/** Заголовки, которые API Gateway передаёт в сервисы после проверки JWT. */
public final class TmsHeaders {
    public static final String USER_ID = "X-User-Id";
    public static final String COMPANY_ID = "X-Company-Id";
    public static final String ROLE = "X-Role";
    public static final String USER_NAME = "X-User-Name";
    public static final String TOKEN_ID = "X-Token-Id";
    public static final String TOKEN_EXP = "X-Token-Exp";
    public static final String TRACE_ID = "X-Trace-Id";
    public static final String GATEWAY_SECRET = "X-Gateway-Secret";
    public static final String INTERNAL_TOKEN = "X-Internal-Token";

    private TmsHeaders() {
    }
}
