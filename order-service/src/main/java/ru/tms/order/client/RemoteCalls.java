package ru.tms.order.client;

import feign.FeignException;
import org.springframework.cloud.client.circuitbreaker.NoFallbackAvailableException;

/** Разбор ошибок удалённых вызовов (клиенты OpenFeign обёрнуты Circuit Breaker). */
public final class RemoteCalls {
    private RemoteCalls() {
    }

    public static Throwable unwrap(Throwable e) {
        Throwable t = e;
        while (t instanceof NoFallbackAvailableException && t.getCause() != null) {
            t = t.getCause();
        }
        return t;
    }

    public static int status(Throwable e) {
        return unwrap(e) instanceof FeignException fe ? fe.status() : -1;
    }

    public static boolean isConflict(Throwable e, String code) {
        Throwable t = unwrap(e);
        return t instanceof FeignException fe && fe.status() == 409 && fe.contentUTF8().contains(code);
    }
}
