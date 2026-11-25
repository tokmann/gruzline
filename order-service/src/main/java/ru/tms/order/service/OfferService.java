package ru.tms.order.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.tms.common.error.ApiException;
import ru.tms.common.error.ErrorCode;
import ru.tms.common.outbox.OutboxService;
import ru.tms.common.security.Role;
import ru.tms.common.security.UserContext;
import ru.tms.order.client.ClientDtos.CompanyInfo;
import ru.tms.order.client.ClientDtos.VehicleInfo;
import ru.tms.order.client.IdentityClient;
import ru.tms.order.domain.Offer;
import ru.tms.order.domain.OfferStatus;
import ru.tms.order.domain.Order;
import ru.tms.order.domain.OrderStatus;
import ru.tms.order.dto.OrderDtos.CreateOfferRequest;
import ru.tms.order.repository.OfferRepository;
import ru.tms.order.repository.OrderRepository;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Отклики перевозчиков на заявки. */
@Service
public class OfferService {
    private final OfferRepository offers;
    private final OrderRepository orders;
    private final IdentityClient identity;
    private final OutboxService outbox;
    private final MarketCache marketCache;

    public OfferService(OfferRepository offers, OrderRepository orders, IdentityClient identity, OutboxService outbox,
                        MarketCache marketCache) {
        this.offers = offers;
        this.orders = orders;
        this.identity = identity;
        this.outbox = outbox;
        this.marketCache = marketCache;
    }

    @Transactional
    public Offer create(UUID orderId, CreateOfferRequest req, UserContext ctx) {
        ctx.requireRole(Role.CARRIER);
        Order order = orders.findById(orderId).orElseThrow(() -> ApiException.notFound("Заявка"));
        if (order.getStatus() != OrderStatus.PUBLISHED) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION, "Откликнуться можно только на опубликованную заявку");
        }
        if (offers.existsByOrderIdAndCarrierCompanyIdAndStatus(orderId, ctx.companyId(), OfferStatus.PENDING)) {
            throw new ApiException(ErrorCode.CONFLICT, "Ваша компания уже откликнулась на эту заявку");
        }
        VehicleInfo vehicle = identity.vehicle(req.vehicleId());
        if (!vehicle.companyId().equals(ctx.companyId()) || !vehicle.active()) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Транспортное средство не принадлежит вашей компании");
        }
        CompanyInfo carrier = identity.company(ctx.companyId());
        Offer offer = offers.save(new Offer(orderId, ctx.companyId(), carrier.name(), vehicle.id(), vehicle.plateNumber(),
                vehicle.model(), req.proposedPrice().amount(), req.comment(), ctx.userId()));
        outbox.publish(orderId, "OfferCreated", Map.of(
                "orderId", orderId, "number", order.getNumber(), "offerId", offer.getId(),
                "shipperCompanyId", order.getShipperCompanyId(), "carrierCompanyName", carrier.name(),
                "proposedPrice", offer.getProposedPrice()));
        marketCache.evictAfterCommit();
        return offer;
    }

    @Transactional(readOnly = true)
    public List<Offer> listByOrder(UUID orderId, UserContext ctx) {
        Order order = orders.findById(orderId).orElseThrow(() -> ApiException.notFound("Заявка"));
        return switch (ctx.role()) {
            case SHIPPER -> {
                ctx.requireCompany(order.getShipperCompanyId());
                yield offers.findByOrderIdOrderByCreatedAt(orderId);
            }
            case CARRIER -> offers.findByOrderIdAndCarrierCompanyIdOrderByCreatedAt(orderId, ctx.companyId());
            case DISPATCHER, ADMIN -> offers.findByOrderIdOrderByCreatedAt(orderId);
        };
    }

    @Transactional(readOnly = true)
    public Map<Offer, Order> myOffers(UserContext ctx) {
        ctx.requireRole(Role.CARRIER);
        List<Offer> list = offers.findByCarrierCompanyIdOrderByCreatedAtDesc(ctx.companyId());
        Map<UUID, Order> byId = orders.findAllById(list.stream().map(Offer::getOrderId).distinct().toList()).stream()
                .collect(Collectors.toMap(Order::getId, Function.identity()));
        Map<Offer, Order> result = new java.util.LinkedHashMap<>();
        list.forEach(o -> result.put(o, byId.get(o.getOrderId())));
        return result;
    }

    @Transactional(readOnly = true)
    public Order orderOf(Offer offer) {
        return orders.findById(offer.getOrderId()).orElse(null);
    }
}
