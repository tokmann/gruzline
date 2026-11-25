package ru.tms.order.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.tms.common.security.UserContext;
import ru.tms.order.domain.Offer;
import ru.tms.order.dto.OrderDtos.*;
import ru.tms.order.saga.AssignCarrierSaga;
import ru.tms.order.service.OfferService;
import ru.tms.order.service.OrderMapper;

import java.util.List;
import java.util.UUID;

@Tag(name = "Отклики")
@RestController
@RequestMapping("/api")
public class OfferController {
    private final OfferService offerService;
    private final AssignCarrierSaga saga;
    private final OrderMapper mapper;

    public OfferController(OfferService offerService, AssignCarrierSaga saga, OrderMapper mapper) {
        this.offerService = offerService;
        this.saga = saga;
        this.mapper = mapper;
    }

    @Operation(summary = "Отклики по заявке: владельцу — все, перевозчику — только свои")
    @GetMapping("/orders/{orderId}/offers")
    public List<OfferResponse> list(@PathVariable UUID orderId, UserContext ctx) {
        return offerService.listByOrder(orderId, ctx).stream().map(o -> mapper.toResponse(o, null)).toList();
    }

    @Operation(summary = "Откликнуться на заявку")
    @PostMapping("/orders/{orderId}/offers")
    public ResponseEntity<OfferResponse> create(@PathVariable UUID orderId, @Valid @RequestBody CreateOfferRequest req,
                                                UserContext ctx) {
        Offer offer = offerService.create(orderId, req, ctx);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toResponse(offer, null));
    }

    @Operation(summary = "Принять отклик — запускает сагу назначения перевозчика")
    @PostMapping("/offers/{offerId}/accept")
    public OrderResponse accept(@PathVariable UUID offerId, UserContext ctx) {
        return mapper.toResponse(saga.execute(offerId, ctx));
    }

    @Operation(summary = "Отклики компании-перевозчика")
    @GetMapping("/offers/my")
    public List<OfferResponse> my(UserContext ctx) {
        return offerService.myOffers(ctx).entrySet().stream().map(e -> mapper.toResponse(e.getKey(), e.getValue())).toList();
    }
}
