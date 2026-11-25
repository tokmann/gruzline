package ru.tms.order.service;

import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;
import ru.tms.order.domain.Offer;
import ru.tms.order.domain.Order;
import ru.tms.common.web.PageResponse;
import ru.tms.order.dto.OrderDtos.*;

import java.util.List;
import java.util.function.Function;

/** Преобразование сущностей в DTO (паттерн Data Mapper): клиент не видит служебных полей хранения. */
@Component
public class OrderMapper {

    public OrderResponse toResponse(Order o) {
        List<CargoDto> cargo = o.getCargo().stream()
                .map(c -> new CargoDto(c.getName(), c.getCargoType(), c.getWeightKg(), c.getVolumeM3(), c.getPackaging()))
                .toList();
        List<RoutePointDto> route = o.getRoute().stream()
                .map(p -> new RoutePointDto(p.getSeq(), p.getType(), p.getCity(), p.getAddress(), p.getLat(), p.getLon(),
                        p.getPlannedAt()))
                .toList();
        return new OrderResponse(o.getId(), o.getNumber(), o.getStatus(), o.getShipperCompanyId(),
                o.getShipperCompanyName(), cargo, route, o.getLoadingDate(), o.getDeliveryDate(),
                new Money(o.getPriceAmount(), o.getCurrency()), o.getComment(), o.getOffersCount(),
                o.getAcceptedOfferId(), o.getTripId(), o.getCancelReason(), o.getCreatedAt(), o.getUpdatedAt());
    }

    public OfferResponse toResponse(Offer f, Order order) {
        OrderBrief brief = order == null ? null : new OrderBrief(order.getNumber(), order.fromCity(), order.toCity(),
                order.getLoadingDate(), order.getStatus(), order.getShipperCompanyName(), order.getTripId());
        return new OfferResponse(f.getId(), f.getOrderId(), f.getCarrierCompanyId(), f.getCarrierCompanyName(),
                f.getVehicleId(), f.getVehiclePlate(), f.getVehicleModel(), new Money(f.getProposedPrice(), "RUB"),
                f.getComment(), f.getStatus(), f.getCreatedAt(), brief);
    }

    public <E, D> PageResponse<D> page(Page<E> page, Function<E, D> fn) {
        return PageResponse.of(page, fn);
    }
}
