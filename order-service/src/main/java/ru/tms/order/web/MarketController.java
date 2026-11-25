package ru.tms.order.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.tms.common.security.Role;
import ru.tms.common.security.UserContext;
import ru.tms.order.dto.OrderDtos.OrderResponse;
import ru.tms.common.web.PageResponse;
import ru.tms.order.service.MarketQueryService;

@Tag(name = "Биржа заявок")
@RestController
@RequestMapping("/api/market")
public class MarketController {
    private final MarketQueryService market;

    public MarketController(MarketQueryService market) {
        this.market = market;
    }

    @Operation(summary = "Опубликованные заявки: фильтр по городам и по радиусу от точки (lat, lon)")
    @GetMapping("/orders")
    public PageResponse<OrderResponse> search(@RequestParam(required = false) String fromCity,
                                              @RequestParam(required = false) String toCity,
                                              @RequestParam(required = false) Double lat,
                                              @RequestParam(required = false) Double lon,
                                              @RequestParam(required = false) Double radiusKm,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size,
                                              UserContext ctx) {
        ctx.requireRole(Role.CARRIER, Role.DISPATCHER, Role.ADMIN);
        return market.search(fromCity, toCity, lat, lon, radiusKm, page, Math.min(size, 100));
    }
}
