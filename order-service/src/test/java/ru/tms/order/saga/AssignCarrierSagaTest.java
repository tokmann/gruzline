package ru.tms.order.saga;

import feign.FeignException;
import feign.Request;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import ru.tms.common.error.ApiException;
import ru.tms.common.error.ErrorCode;
import ru.tms.common.outbox.OutboxService;
import ru.tms.common.security.Role;
import ru.tms.common.security.UserContext;
import ru.tms.order.client.ClientDtos.DocumentRef;
import ru.tms.order.client.ClientDtos.TripRef;
import ru.tms.order.client.DocumentClient;
import ru.tms.order.client.TripClient;
import ru.tms.order.domain.*;
import ru.tms.order.repository.OfferRepository;
import ru.tms.order.repository.OrderRepository;
import ru.tms.order.service.MarketCache;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DisplayName("Сага назначения перевозчика")
class AssignCarrierSagaTest {
    private OrderRepository orders;
    private OfferRepository offers;
    private TripClient trips;
    private DocumentClient documents;
    private OutboxService outbox;
    private AssignCarrierSaga saga;
    private Order order;
    private Offer offer;
    private UserContext shipper;

    /** Менеджер транзакций-заглушка: модульный тест проверяет логику саги без базы данных. */
    static class NoopTxManager extends AbstractPlatformTransactionManager {
        @Override protected Object doGetTransaction() { return new Object(); }
        @Override protected void doBegin(Object tx, TransactionDefinition def) { }
        @Override protected void doCommit(DefaultTransactionStatus status) { }
        @Override protected void doRollback(DefaultTransactionStatus status) { }
    }

    @BeforeEach
    void setUp() {
        orders = mock(OrderRepository.class);
        offers = mock(OfferRepository.class);
        trips = mock(TripClient.class);
        documents = mock(DocumentClient.class);
        outbox = mock(OutboxService.class);
        saga = new AssignCarrierSaga(orders, offers, trips, documents, outbox, mock(MarketCache.class),
                new TransactionTemplate(new NoopTxManager()));

        UUID shipperCompany = UUID.randomUUID();
        order = new Order("ORD-2026-000007", shipperCompany, "ООО «Груз»", UUID.randomUUID(), Instant.now(),
                Instant.now().plusSeconds(86400), new BigDecimal("90000"), "RUB", null);
        ReflectionTestUtils.setField(order, "id", UUID.randomUUID());
        order.addCargo("Кирпич", CargoType.BUILDING, new BigDecimal("18000"), new BigDecimal("22"), "поддоны");
        order.addRoutePoint(PointType.LOADING, "Москва", null, 55.75, 37.61, Instant.now());
        order.addRoutePoint(PointType.UNLOADING, "Казань", null, 55.79, 49.10, Instant.now());
        order.publish();
        offer = new Offer(order.getId(), UUID.randomUUID(), "ООО «Транс»", UUID.randomUUID(), "А123ВС77", "КАМАЗ",
                new BigDecimal("88000"), null, UUID.randomUUID());
        ReflectionTestUtils.setField(offer, "id", UUID.randomUUID());
        shipper = new UserContext(UUID.randomUUID(), shipperCompany, Role.SHIPPER, "Петров", null, 0, "t");

        when(orders.findById(order.getId())).thenReturn(Optional.of(order));
        when(offers.findById(offer.getId())).thenReturn(Optional.of(offer));
        when(offers.findByOrderIdAndStatus(any(), eq(OfferStatus.PENDING))).thenReturn(List.of());
    }

    @Test
    @DisplayName("успешная сага: рейс и накладная созданы, заявка ASSIGNED, событие OrderAssigned")
    void success() {
        UUID tripId = UUID.randomUUID();
        when(trips.createTrip(any())).thenReturn(new TripRef(tripId, "PLANNED"));
        when(documents.createWaybill(any())).thenReturn(new DocumentRef(UUID.randomUUID(), "ТН-2026-000007", "DRAFT"));

        Order result = saga.execute(offer.getId(), shipper);

        assertThat(result.getStatus()).isEqualTo(OrderStatus.ASSIGNED);
        assertThat(result.getTripId()).isEqualTo(tripId);
        assertThat(offer.getStatus()).isEqualTo(OfferStatus.ACCEPTED);
        verify(outbox).publish(eq(order.getId()), eq("OrderAssigned"), any(Map.class));
        verify(trips, never()).cancelTrip(any());
    }

    @Test
    @DisplayName("сбой шага 3: рейс отменяется, заявка возвращается в PUBLISHED, отклик REJECTED")
    void compensationAfterStep3Failure() {
        UUID tripId = UUID.randomUUID();
        when(trips.createTrip(any())).thenReturn(new TripRef(tripId, "PLANNED"));
        when(documents.createWaybill(any())).thenThrow(feignError(503, "{\"code\":\"SERVICE_UNAVAILABLE\"}"));

        assertThatThrownBy(() -> saga.execute(offer.getId(), shipper))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).code()).isEqualTo(ErrorCode.ASSIGNMENT_FAILED);

        verify(trips).cancelTrip(tripId);                                     // компенсация шага 2
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PUBLISHED);       // компенсация шага 1
        assertThat(offer.getStatus()).isEqualTo(OfferStatus.REJECTED);
        verify(outbox, never()).publish(any(), eq("OrderAssigned"), any());
    }

    @Test
    @DisplayName("ТС занято: шаг 2 отклонён с VEHICLE_BUSY, отменять рейс не нужно")
    void vehicleBusy() {
        when(trips.createTrip(any())).thenThrow(feignError(409, "{\"code\":\"VEHICLE_BUSY\"}"));

        assertThatThrownBy(() -> saga.execute(offer.getId(), shipper))
                .extracting(e -> ((ApiException) e).code()).isEqualTo(ErrorCode.VEHICLE_BUSY);

        verify(trips, never()).cancelTrip(any());
        verify(documents, never()).createWaybill(any());
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PUBLISHED);
    }

    @Test
    @DisplayName("чужой отклик принять нельзя (проверка владения)")
    void foreignCompany() {
        UserContext stranger = new UserContext(UUID.randomUUID(), UUID.randomUUID(), Role.SHIPPER, "Чужой", null, 0, "t");
        assertThatThrownBy(() -> saga.execute(offer.getId(), stranger))
                .extracting(e -> ((ApiException) e).code()).isEqualTo(ErrorCode.FORBIDDEN);
        verifyNoInteractions(trips, documents);
    }

    private static FeignException feignError(int status, String body) {
        Request request = Request.create(Request.HttpMethod.POST, "/internal", Map.of(), null, StandardCharsets.UTF_8, null);
        return FeignException.errorStatus("call", feign.Response.builder().status(status).request(request)
                .headers(Map.of()).body(body, StandardCharsets.UTF_8).build());
    }
}
