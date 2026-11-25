package ru.tms.order.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.tms.common.security.UserContext;
import ru.tms.order.domain.Order;
import ru.tms.order.domain.OrderStatus;
import ru.tms.common.web.PageResponse;
import ru.tms.order.dto.OrderDtos.*;
import ru.tms.order.service.OrderMapper;
import ru.tms.order.service.OrderService;

import java.net.URI;
import java.util.UUID;

/** Контроллер заявок (Controller паттерна MVC): разбор запроса, вызов модели, формирование ответа. */
@Tag(name = "Заявки")
@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orderService;
    private final OrderMapper mapper;

    public OrderController(OrderService orderService, OrderMapper mapper) {
        this.orderService = orderService;
        this.mapper = mapper;
    }

    @Operation(summary = "Заявки компании-грузовладельца; для диспетчера и администратора — все заявки")
    @GetMapping
    public PageResponse<OrderResponse> list(@RequestParam(required = false) OrderStatus status,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "20") int size,
                                            UserContext ctx) {
        var pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        return mapper.page(orderService.list(status, ctx, pageable), mapper::toResponse);
    }

    @Operation(summary = "Создать заявку в статусе DRAFT")
    @PostMapping
    public ResponseEntity<OrderResponse> create(@Valid @RequestBody CreateOrderRequest req, UserContext ctx) {
        Order order = orderService.create(req, ctx);
        return ResponseEntity.created(URI.create("/api/orders/" + order.getId())).body(mapper.toResponse(order));
    }

    @Operation(summary = "Карточка заявки")
    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable UUID id, UserContext ctx) {
        return mapper.toResponse(orderService.get(id, ctx));
    }

    @Operation(summary = "Опубликовать заявку (DRAFT → PUBLISHED)")
    @PostMapping("/{id}/publish")
    public OrderResponse publish(@PathVariable UUID id, UserContext ctx) {
        return mapper.toResponse(orderService.publish(id, ctx));
    }

    @Operation(summary = "Отменить заявку")
    @PostMapping("/{id}/cancel")
    public OrderResponse cancel(@PathVariable UUID id, @Valid @RequestBody(required = false) CancelRequest req, UserContext ctx) {
        return mapper.toResponse(orderService.cancel(id, req == null ? null : req.reason(), ctx));
    }
}
