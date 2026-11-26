package ru.tms.trip.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.tms.common.security.UserContext;
import ru.tms.common.web.PageResponse;
import ru.tms.trip.domain.TripStatus;
import ru.tms.trip.dto.TripDtos.*;
import ru.tms.trip.repository.CheckpointRepository;
import ru.tms.trip.service.TripMapper;
import ru.tms.trip.service.TripService;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Tag(name = "Рейсы")
@RestController
@RequestMapping("/api/trips")
public class TripController {
    private final TripService trips;
    private final TripMapper mapper;
    private final CheckpointRepository checkpoints;

    public TripController(TripService trips, TripMapper mapper, CheckpointRepository checkpoints) {
        this.trips = trips;
        this.mapper = mapper;
        this.checkpoints = checkpoints;
    }

    @Operation(summary = "Рейсы участника; для диспетчера и администратора — все")
    @GetMapping
    public PageResponse<TripResponse> list(@RequestParam(required = false) TripStatus status,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size, UserContext ctx) {
        var pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "plannedStart"));
        return PageResponse.of(trips.list(status, ctx, pageable), t -> mapper.toResponse(t, ctx, false));
    }

    @Operation(summary = "Количество рейсов по статусам (диспетчер)")
    @GetMapping("/stats")
    public Map<TripStatus, Long> stats(UserContext ctx) {
        return trips.stats(ctx);
    }

    @Operation(summary = "Рейс с историей статусов и доступными переходами")
    @GetMapping("/{id}")
    public TripResponse get(@PathVariable UUID id, UserContext ctx) {
        return mapper.toResponse(trips.get(id, ctx), ctx, true);
    }

    @Operation(summary = "Рейс по заявке (для агрегированной карточки заявки)")
    @GetMapping("/by-order/{orderId}")
    public TripResponse byOrder(@PathVariable UUID orderId, UserContext ctx) {
        return mapper.toResponse(trips.byOrder(orderId, ctx), ctx, true);
    }

    @Operation(summary = "Сменить статус рейса по диаграмме состояний")
    @PostMapping("/{id}/status")
    public TripResponse changeStatus(@PathVariable UUID id, @Valid @RequestBody ChangeStatusRequest req, UserContext ctx) {
        return mapper.toResponse(trips.changeStatus(id, req.status(), req.comment(), ctx), ctx, true);
    }

    @Operation(summary = "Контрольные точки маршрута")
    @GetMapping("/{id}/checkpoints")
    public List<CheckpointResponse> checkpoints(@PathVariable UUID id, UserContext ctx) {
        trips.get(id, ctx);
        return checkpoints.findByTripIdOrderByRecordedAtDesc(id).stream().map(mapper::checkpoint).toList();
    }

    @Operation(summary = "Отметить контрольную точку")
    @PostMapping("/{id}/checkpoints")
    public ResponseEntity<CheckpointResponse> addCheckpoint(@PathVariable UUID id, @Valid @RequestBody CheckpointRequest req,
                                                            UserContext ctx) {
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.checkpoint(trips.addCheckpoint(id, req, ctx)));
    }
}
