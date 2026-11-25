package ru.tms.order.saga;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.tms.order.domain.Order;
import ru.tms.order.domain.OrderStatus;
import ru.tms.order.repository.OrderRepository;

import java.time.Duration;
import java.time.Instant;

/** Находит саги, прерванные сбоем оркестратора (заявка «зависла» в CARRIER_PENDING), и доводит их до конца. */
@Component
public class SagaRecoveryJob {
    private static final Logger log = LoggerFactory.getLogger(SagaRecoveryJob.class);
    private final OrderRepository orders;
    private final AssignCarrierSaga saga;
    private final Duration stuckAfter;

    public SagaRecoveryJob(OrderRepository orders, AssignCarrierSaga saga,
                           @Value("${tms.saga.stuck-after:PT2M}") Duration stuckAfter) {
        this.orders = orders;
        this.saga = saga;
        this.stuckAfter = stuckAfter;
    }

    @Scheduled(fixedDelayString = "${tms.saga.recovery-interval-ms:60000}", initialDelay = 30000)
    public void recoverStuckSagas() {
        for (Order order : orders.findByStatusAndUpdatedAtBefore(OrderStatus.CARRIER_PENDING, Instant.now().minus(stuckAfter))) {
            log.info("обнаружена незавершённая сага по заявке {}", order.getNumber());
            saga.recover(order.getId());
        }
    }
}
