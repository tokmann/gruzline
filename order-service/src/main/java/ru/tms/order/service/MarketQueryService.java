package ru.tms.order.service;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.tms.order.domain.Order;
import ru.tms.order.dto.OrderDtos.OrderResponse;
import ru.tms.common.web.PageResponse;
import ru.tms.order.repository.OrderRepository;

import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Чтение биржи заявок (сторона чтения CQRS). Результат кэшируется в Redis по паттерну Cache-Aside:
 * при промахе выполняется запрос к PostgreSQL, ответ помещается в кэш на 30 секунд.
 */
@Service
public class MarketQueryService {
    private final OrderRepository orders;
    private final OrderMapper mapper;

    public MarketQueryService(OrderRepository orders, OrderMapper mapper) {
        this.orders = orders;
        this.mapper = mapper;
    }

    @Cacheable(cacheNames = MarketCache.NAME,
            key = "#fromCity + '|' + #toCity + '|' + #lat + '|' + #lon + '|' + #radiusKm + '|' + #page + '|' + #size")
    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> search(String fromCity, String toCity, Double lat, Double lon, Double radiusKm,
                                              int page, int size) {
        Double radiusM = lat == null || lon == null ? null : (radiusKm == null ? 100.0 : radiusKm) * 1000;
        Page<UUID> ids = orders.searchMarketIds(blankToNull(fromCity), blankToNull(toCity), radiusM == null ? null : lat,
                radiusM == null ? null : lon, radiusM == null ? 0.0 : radiusM, PageRequest.of(page, size));
        Map<UUID, Order> byId = orders.findAllById(ids.getContent()).stream()
                .collect(Collectors.toMap(Order::getId, Function.identity()));
        return mapper.page(ids.map(byId::get), mapper::toResponse);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
