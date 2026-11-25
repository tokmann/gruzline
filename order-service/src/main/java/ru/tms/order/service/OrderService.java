package ru.tms.order.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.tms.common.error.ApiException;
import ru.tms.common.error.ErrorCode;
import ru.tms.common.outbox.OutboxService;
import ru.tms.common.security.Role;
import ru.tms.common.security.UserContext;
import ru.tms.order.client.IdentityClient;
import ru.tms.order.domain.Order;
import ru.tms.order.domain.OrderStatus;
import ru.tms.order.domain.PointType;
import ru.tms.order.dto.OrderDtos.*;
import ru.tms.order.repository.OfferRepository;
import ru.tms.order.repository.OrderRepository;

import java.time.Year;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Прикладная логика заявок: создание, публикация, отмена, чтение с проверкой прав. */
@Service
public class OrderService {
    private final OrderRepository orders;
    private final OfferRepository offers;
    private final OutboxService outbox;
    private final IdentityClient identity;
    private final MarketCache marketCache;

    public OrderService(OrderRepository orders, OfferRepository offers, OutboxService outbox, IdentityClient identity,
                        MarketCache marketCache) {
        this.orders = orders;
        this.offers = offers;
        this.outbox = outbox;
        this.identity = identity;
        this.marketCache = marketCache;
    }

    @Transactional
    public Order create(CreateOrderRequest req, UserContext ctx) {
        ctx.requireRole(Role.SHIPPER);
        if (req.deliveryDate().isBefore(req.loadingDate())) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Дата доставки не может быть раньше даты погрузки");
        }
        if (req.route().getFirst().type() != PointType.LOADING || req.route().getLast().type() != PointType.UNLOADING) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Маршрут начинается погрузкой и заканчивается выгрузкой");
        }
        String companyName = identity.company(ctx.companyId()).name();
        String number = "ORD-%d-%06d".formatted(Year.now().getValue(), orders.nextNumber());
        Order order = new Order(number, ctx.companyId(), companyName, ctx.userId(), req.loadingDate(), req.deliveryDate(),
                req.price().amount(), req.price().currency(), req.comment());
        req.cargo().forEach(c -> order.addCargo(c.name(), c.cargoType(), c.weightKg(), c.volumeM3(), c.packaging()));
        req.route().forEach(p -> order.addRoutePoint(p.type(), p.city(), p.address(), p.lat(), p.lon(), p.plannedAt()));
        return orders.save(order);
    }

    @Transactional
    public Order publish(UUID id, UserContext ctx) {
        Order order = ownOrder(id, ctx);
        order.publish();
        outbox.publish(order.getId(), "OrderPublished", event(order));
        marketCache.evictAfterCommit();
        return order;
    }

    @Transactional
    public Order cancel(UUID id, String reason, UserContext ctx) {
        Order order = ownOrder(id, ctx);
        if (order.getStatus() == OrderStatus.ASSIGNED) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION, "Перевозчик уже назначен: отмените рейс через диспетчера");
        }
        order.cancel(reason);
        outbox.publish(order.getId(), "OrderCancelled", event(order));
        marketCache.evictAfterCommit();
        return order;
    }

    @Transactional(readOnly = true)
    public Page<Order> list(OrderStatus status, UserContext ctx, Pageable pageable) {
        Specification<Order> spec = (root, q, cb) -> cb.conjunction();
        if (ctx.hasRole(Role.SHIPPER)) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("shipperCompanyId"), ctx.companyId()));
        } else if (!ctx.hasRole(Role.DISPATCHER, Role.ADMIN)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Перевозчик ищет заявки на бирже: /api/market/orders");
        }
        if (status != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("status"), status));
        }
        return orders.findAll(spec, pageable);
    }

    @Transactional(readOnly = true)
    public Order get(UUID id, UserContext ctx) {
        Order order = find(id);
        boolean allowed = switch (ctx.role()) {
            case SHIPPER -> order.getShipperCompanyId().equals(ctx.companyId());
            case DISPATCHER, ADMIN -> true;
            case CARRIER -> order.getStatus() == OrderStatus.PUBLISHED
                    || offers.existsByOrderIdAndCarrierCompanyId(id, ctx.companyId());
        };
        if (!allowed) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Нет доступа к заявке");
        }
        return order;
    }

    public Order find(UUID id) {
        return orders.findById(id).orElseThrow(() -> ApiException.notFound("Заявка"));
    }

    private Order ownOrder(UUID id, UserContext ctx) {
        ctx.requireRole(Role.SHIPPER);
        Order order = find(id);
        ctx.requireCompany(order.getShipperCompanyId());
        return order;
    }

    /** Полезная нагрузка событий заявки. */
    public static Map<String, Object> event(Order o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("orderId", o.getId());
        m.put("number", o.getNumber());
        m.put("status", o.getStatus());
        m.put("shipperCompanyId", o.getShipperCompanyId());
        m.put("fromCity", o.fromCity());
        m.put("toCity", o.toCity());
        m.put("tripId", o.getTripId());
        return m;
    }
}
