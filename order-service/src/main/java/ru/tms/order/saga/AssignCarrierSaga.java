package ru.tms.order.saga;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import ru.tms.common.error.ApiException;
import ru.tms.common.error.ErrorCode;
import ru.tms.common.outbox.OutboxService;
import ru.tms.common.security.Role;
import ru.tms.common.security.UserContext;
import ru.tms.order.client.ClientDtos.CreateTripCommand;
import ru.tms.order.client.ClientDtos.CreateWaybillCommand;
import ru.tms.order.client.ClientDtos.TripRef;
import ru.tms.order.client.DocumentClient;
import ru.tms.order.client.RemoteCalls;
import ru.tms.order.client.TripClient;
import ru.tms.order.domain.Offer;
import ru.tms.order.domain.OfferStatus;
import ru.tms.order.domain.Order;
import ru.tms.order.domain.OrderStatus;
import ru.tms.order.repository.OfferRepository;
import ru.tms.order.repository.OrderRepository;
import ru.tms.order.service.MarketCache;
import ru.tms.order.service.OrderService;

import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Сага назначения перевозчика (оркестрация). Каждый шаг — локальная транзакция своего сервиса;
 * при сбое выполняются компенсирующие транзакции в обратном порядке.
 * <ol>
 *   <li>Order Service: заявка → CARRIER_PENDING, отклик → ACCEPTED;</li>
 *   <li>Trip Service: создание рейса (POST /internal/trips);</li>
 *   <li>Document Service: черновик транспортной накладной (POST /internal/documents/waybills).</li>
 * </ol>
 * Удалённые вызовы выполняются вне транзакции базы данных. Шаги 2 и 3 идемпотентны по offerId,
 * поэтому прерванную сагу можно безопасно повторить (SagaRecoveryJob).
 */
@Service
public class AssignCarrierSaga {
    private static final Logger log = LoggerFactory.getLogger(AssignCarrierSaga.class);

    private final OrderRepository orders;
    private final OfferRepository offers;
    private final TripClient trips;
    private final DocumentClient documents;
    private final OutboxService outbox;
    private final MarketCache marketCache;
    private final TransactionTemplate tx;

    public AssignCarrierSaga(OrderRepository orders, OfferRepository offers, TripClient trips, DocumentClient documents,
                             OutboxService outbox, MarketCache marketCache, TransactionTemplate tx) {
        this.orders = orders;
        this.offers = offers;
        this.trips = trips;
        this.documents = documents;
        this.outbox = outbox;
        this.marketCache = marketCache;
        this.tx = tx;
    }

    /** Запуск саги по команде грузовладельца «Принять отклик». */
    public Order execute(UUID offerId, UserContext ctx) {
        ctx.requireRole(Role.SHIPPER);
        UUID orderId = tx.execute(status -> reserve(offerId, ctx));      // шаг 1
        return continueFrom(orderId);
    }

    /** Шаг 1 — локальная транзакция Order Service. */
    private UUID reserve(UUID offerId, UserContext ctx) {
        Offer offer = offers.findById(offerId).orElseThrow(() -> ApiException.notFound("Отклик"));
        Order order = orders.findById(offer.getOrderId()).orElseThrow(() -> ApiException.notFound("Заявка"));
        ctx.requireCompany(order.getShipperCompanyId());
        if (order.getStatus() != OrderStatus.PUBLISHED) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION, "Перевозчика можно выбрать только для опубликованной заявки");
        }
        order.reserveFor(offer.getId());
        offer.accept();
        orders.saveAndFlush(order);   // проверка версии (оптимистическая блокировка) — до удалённых вызовов
        marketCache.evictAfterCommit();
        log.info("сага {}: шаг 1 — заявка зарезервирована за откликом {}", order.getNumber(), offer.getId());
        return order.getId();
    }

    /** Шаги 2–3 и завершение; используется и при восстановлении прерванной саги. */
    Order continueFrom(UUID orderId) {
        CommandPair commands = tx.execute(status -> buildCommands(orderId));
        TripRef trip;
        try {
            trip = trips.createTrip(commands.trip());                                         // шаг 2
            log.info("сага {}: шаг 2 — рейс {} создан", commands.trip().orderNumber(), trip.id());
        } catch (Exception e) {
            log.warn("сага {}: шаг 2 не выполнен: {}", commands.trip().orderNumber(), RemoteCalls.unwrap(e).getMessage());
            compensate(orderId, null);
            if (RemoteCalls.isConflict(e, "VEHICLE_BUSY")) {
                throw new ApiException(ErrorCode.VEHICLE_BUSY, "Транспортное средство перевозчика уже назначено на другой рейс", e);
            }
            throw new ApiException(ErrorCode.ASSIGNMENT_FAILED, "Не удалось создать рейс, перевозчик не назначен", e);
        }
        try {
            documents.createWaybill(new CreateWaybillCommand(trip.id(), commands.waybill().offerId(),     // шаг 3
                    commands.waybill().orderNumber(), commands.waybill().shipperCompanyId(),
                    commands.waybill().carrierCompanyId()));
            log.info("сага {}: шаг 3 — черновик накладной создан", commands.trip().orderNumber());
        } catch (Exception e) {
            log.warn("сага {}: шаг 3 не выполнен: {}", commands.trip().orderNumber(), RemoteCalls.unwrap(e).getMessage());
            compensate(orderId, trip.id());
            throw new ApiException(ErrorCode.ASSIGNMENT_FAILED, "Не удалось оформить накладную, перевозчик не назначен", e);
        }
        return tx.execute(status -> finish(orderId, trip.id()));
    }

    /** Завершение саги: заявка → ASSIGNED, остальные отклики отклоняются, публикуется OrderAssigned. */
    private Order finish(UUID orderId, UUID tripId) {
        Order order = orders.findById(orderId).orElseThrow();
        order.assign(tripId);
        Offer accepted = offers.findById(order.getAcceptedOfferId()).orElseThrow();
        offers.findByOrderIdAndStatus(orderId, OfferStatus.PENDING).forEach(Offer::reject);
        Map<String, Object> event = OrderService.event(order);
        event.put("carrierCompanyId", accepted.getCarrierCompanyId());
        event.put("carrierCompanyName", accepted.getCarrierCompanyName());
        outbox.publish(orderId, "OrderAssigned", event);
        log.info("сага {}: завершена, перевозчик {} назначен", order.getNumber(), accepted.getCarrierCompanyName());
        return order;
    }

    /**
     * Компенсации в обратном порядке: отмена рейса (шаг 2), затем возврат заявки в PUBLISHED и отклонение отклика (шаг 1).
     * Если отменить рейс не удалось, заявка остаётся в CARRIER_PENDING — компенсацию повторит SagaRecoveryJob.
     */
    void compensate(UUID orderId, UUID tripId) {
        if (tripId != null) {
            try {
                trips.cancelTrip(tripId);
                log.info("сага: компенсация шага 2 — рейс {} отменён", tripId);
            } catch (Exception e) {
                log.error("сага: рейс {} не отменён, повтор при восстановлении: {}", tripId, RemoteCalls.unwrap(e).getMessage());
                throw new ApiException(ErrorCode.ASSIGNMENT_FAILED, "Перевозчик не назначен; компенсация будет повторена", e);
            }
        }
        tx.executeWithoutResult(status -> {
            Order order = orders.findById(orderId).orElseThrow();
            UUID offerId = order.getAcceptedOfferId();
            order.releaseReservation();
            if (offerId != null) {
                offers.findById(offerId).ifPresent(Offer::reject);
            }
            marketCache.evictAfterCommit();
            log.info("сага {}: компенсация шага 1 — заявка снова опубликована", order.getNumber());
        });
    }

    /** Восстановление прерванной саги: повтор идемпотентных шагов либо компенсация. */
    public void recover(UUID orderId) {
        try {
            continueFrom(orderId);
            log.info("сага восстановлена и завершена для заявки {}", orderId);
        } catch (Exception e) {
            log.warn("восстановление саги для заявки {} завершилось компенсацией: {}", orderId, e.getMessage());
        }
    }

    private CommandPair buildCommands(UUID orderId) {
        Order order = orders.findById(orderId).orElseThrow();
        Offer offer = offers.findById(order.getAcceptedOfferId()).orElseThrow();
        String cargo = order.getCargo().stream().map(c -> c.getName()).collect(Collectors.joining(", "));
        java.math.BigDecimal weight = order.getCargo().stream().map(c -> c.getWeightKg())
                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
        CreateTripCommand trip = new CreateTripCommand(order.getId(), offer.getId(), order.getNumber(),
                order.getShipperCompanyId(), order.getShipperCompanyName(), offer.getCarrierCompanyId(),
                offer.getCarrierCompanyName(), offer.getVehicleId(), offer.getVehiclePlate(), offer.getVehicleModel(),
                order.fromCity(), order.toCity(), cargo + " (" + weight.stripTrailingZeros().toPlainString() + " кг)",
                offer.getProposedPrice(), order.getLoadingDate(), order.getDeliveryDate());
        CreateWaybillCommand waybill = new CreateWaybillCommand(null, offer.getId(), order.getNumber(),
                order.getShipperCompanyId(), offer.getCarrierCompanyId());
        return new CommandPair(trip, waybill);
    }

    private record CommandPair(CreateTripCommand trip, CreateWaybillCommand waybill) {
    }
}
