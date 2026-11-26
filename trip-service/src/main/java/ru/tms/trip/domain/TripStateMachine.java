package ru.tms.trip.domain;

import ru.tms.common.error.ApiException;
import ru.tms.common.error.ErrorCode;
import ru.tms.common.security.Role;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static ru.tms.trip.domain.TripStatus.*;

/**
 * Диаграмма состояний рейса (рисунок 2.12) в виде таблицы переходов.
 * Для каждого перехода заданы роли, которым он разрешён, и сторожевое условие [ТрН подписана].
 */
public final class TripStateMachine {

    public record Transition(TripStatus from, TripStatus to, Set<Role> roles, boolean requiresSignedWaybill) {
    }

    private static final Set<Role> FIELD = EnumSet.of(Role.CARRIER, Role.DISPATCHER);
    private static final Set<Role> OFFICE = EnumSet.of(Role.DISPATCHER, Role.ADMIN);

    public static final List<Transition> TRANSITIONS = List.of(
            new Transition(PLANNED, LOADING, FIELD, false),
            new Transition(LOADING, IN_TRANSIT, FIELD, true),     // груз принят [ТрН подписана]
            new Transition(IN_TRANSIT, DELAYED, FIELD, false),     // инцидент в пути
            new Transition(DELAYED, IN_TRANSIT, FIELD, false),     // инцидент устранён
            new Transition(IN_TRANSIT, UNLOADING, FIELD, false),
            new Transition(UNLOADING, DELIVERED, FIELD, false),
            new Transition(DELIVERED, CLOSED, OFFICE, false),     // документы проверены диспетчером
            new Transition(PLANNED, CANCELLED, OFFICE, false),
            new Transition(LOADING, CANCELLED, OFFICE, false));

    private TripStateMachine() {
    }

    /** Проверка перехода; при нарушении — ошибка INVALID_TRANSITION или FORBIDDEN. */
    public static void check(TripStatus from, TripStatus to, Role role, boolean waybillSigned) {
        Transition t = TRANSITIONS.stream().filter(x -> x.from() == from && x.to() == to).findFirst()
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_TRANSITION,
                        "Переход " + from + " → " + to + " не предусмотрен жизненным циклом рейса"));
        if (!t.roles().contains(role)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Переход " + from + " → " + to + " недоступен для роли " + role);
        }
        if (t.requiresSignedWaybill() && !waybillSigned) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION, "Начать перевозку можно только после подписания транспортной накладной");
        }
    }

    /** Переходы, доступные пользователю в текущем состоянии (для кнопок интерфейса). */
    public static List<TripStatus> allowed(TripStatus from, Role role, boolean waybillSigned) {
        return TRANSITIONS.stream()
                .filter(t -> t.from() == from && t.roles().contains(role) && (!t.requiresSignedWaybill() || waybillSigned))
                .map(Transition::to)
                .toList();
    }
}
