package ru.tms.trip.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.tms.common.error.ApiException;
import ru.tms.common.error.ErrorCode;
import ru.tms.common.security.Role;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static ru.tms.trip.domain.TripStatus.*;

@DisplayName("Диаграмма состояний рейса")
class TripStateMachineTest {

    @Test
    @DisplayName("основной путь рейса проходится перевозчиком и диспетчером")
    void happyPath() {
        TripStateMachine.check(PLANNED, LOADING, Role.CARRIER, false);
        TripStateMachine.check(LOADING, IN_TRANSIT, Role.CARRIER, true);
        TripStateMachine.check(IN_TRANSIT, DELAYED, Role.CARRIER, true);
        TripStateMachine.check(DELAYED, IN_TRANSIT, Role.CARRIER, true);
        TripStateMachine.check(IN_TRANSIT, UNLOADING, Role.CARRIER, true);
        TripStateMachine.check(UNLOADING, DELIVERED, Role.CARRIER, true);
        TripStateMachine.check(DELIVERED, CLOSED, Role.DISPATCHER, true);
    }

    @Test
    @DisplayName("сторожевое условие [ТрН подписана]")
    void guard() {
        assertThatThrownBy(() -> TripStateMachine.check(LOADING, IN_TRANSIT, Role.CARRIER, false))
                .extracting(e -> ((ApiException) e).code()).isEqualTo(ErrorCode.INVALID_TRANSITION);
        assertThat(TripStateMachine.allowed(LOADING, Role.CARRIER, false)).doesNotContain(IN_TRANSIT);
        assertThat(TripStateMachine.allowed(LOADING, Role.CARRIER, true)).contains(IN_TRANSIT);
    }

    @Test
    @DisplayName("закрыть и отменить рейс может только диспетчер")
    void roles() {
        assertThatThrownBy(() -> TripStateMachine.check(DELIVERED, CLOSED, Role.CARRIER, true))
                .extracting(e -> ((ApiException) e).code()).isEqualTo(ErrorCode.FORBIDDEN);
        assertThatThrownBy(() -> TripStateMachine.check(PLANNED, CANCELLED, Role.SHIPPER, false))
                .extracting(e -> ((ApiException) e).code()).isEqualTo(ErrorCode.FORBIDDEN);
        assertThat(TripStateMachine.allowed(PLANNED, Role.DISPATCHER, false)).containsExactlyInAnyOrder(LOADING, CANCELLED);
    }

    @Test
    @DisplayName("переходы вне диаграммы отклоняются")
    void undefinedTransitions() {
        assertThatThrownBy(() -> TripStateMachine.check(PLANNED, DELIVERED, Role.DISPATCHER, true))
                .extracting(e -> ((ApiException) e).code()).isEqualTo(ErrorCode.INVALID_TRANSITION);
        assertThatThrownBy(() -> TripStateMachine.check(IN_TRANSIT, CANCELLED, Role.DISPATCHER, true))
                .extracting(e -> ((ApiException) e).code()).isEqualTo(ErrorCode.INVALID_TRANSITION);
        assertThat(TripStateMachine.allowed(CLOSED, Role.ADMIN, true)).isEmpty();
    }
}
