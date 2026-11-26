package ru.tms.trip.service;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.tms.common.security.UserContext;
import ru.tms.trip.domain.Checkpoint;
import ru.tms.trip.domain.Trip;
import ru.tms.trip.domain.TripStateMachine;
import ru.tms.trip.dto.TripDtos.*;
import ru.tms.trip.repository.CheckpointRepository;
import ru.tms.trip.repository.TripStatusHistoryRepository;

import java.util.List;

@Component
public class TripMapper {
    private final CheckpointRepository checkpoints;
    private final TripStatusHistoryRepository history;

    public TripMapper(CheckpointRepository checkpoints, TripStatusHistoryRepository history) {
        this.checkpoints = checkpoints;
        this.history = history;
    }

    @Transactional(readOnly = true)
    public TripResponse toResponse(Trip t, UserContext ctx, boolean withHistory) {
        CheckpointResponse last = checkpoints.findFirstByTripIdOrderByRecordedAtDesc(t.getId()).map(this::checkpoint).orElse(null);
        List<HistoryItem> items = withHistory
                ? history.findByTripIdOrderByChangedAtDescIdDesc(t.getId()).stream()
                .map(h -> new HistoryItem(h.getFromStatus(), h.getToStatus(), h.getActorName(), h.getComment(), h.getChangedAt()))
                .toList()
                : List.of();
        boolean mayAct = ctx == null || !ctx.hasRole(ru.tms.common.security.Role.CARRIER) || ctx.companyId().equals(t.getCarrierCompanyId());
        return new TripResponse(t.getId(), t.getOrderId(), t.getOrderNumber(), t.getShipperCompanyId(), t.getShipperCompanyName(),
                t.getCarrierCompanyId(), t.getCarrierCompanyName(), t.getVehicleId(), t.getVehiclePlate(), t.getVehicleModel(),
                t.getFromCity(), t.getToCity(), t.getCargoSummary(), new Money(t.getPrice(), "RUB"), t.getStatus(),
                t.isWaybillSigned(), t.getPlannedStart(), t.getPlannedEnd(), t.getCreatedAt(), t.getUpdatedAt(), last,
                ctx == null || !mayAct ? List.of() : TripStateMachine.allowed(t.getStatus(), ctx.role(), t.isWaybillSigned()),
                items);
    }

    public CheckpointResponse checkpoint(Checkpoint c) {
        return new CheckpointResponse(c.getLat(), c.getLon(), c.getNote(), c.getRecordedAt());
    }
}
