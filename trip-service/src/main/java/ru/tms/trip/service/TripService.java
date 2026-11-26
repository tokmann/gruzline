package ru.tms.trip.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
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
import ru.tms.trip.domain.*;
import ru.tms.trip.dto.TripDtos.*;
import ru.tms.trip.repository.CheckpointRepository;
import ru.tms.trip.repository.TripRepository;
import ru.tms.trip.repository.TripStatusHistoryRepository;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Прикладная логика рейсов. Каждый переход записывается в историю и публикуется событием TripStatusChanged. */
@Service
public class TripService {
    private static final Logger log = LoggerFactory.getLogger(TripService.class);

    private final TripRepository trips;
    private final TripStatusHistoryRepository history;
    private final CheckpointRepository checkpoints;
    private final OutboxService outbox;

    public TripService(TripRepository trips, TripStatusHistoryRepository history, CheckpointRepository checkpoints,
                       OutboxService outbox) {
        this.trips = trips;
        this.history = history;
        this.checkpoints = checkpoints;
        this.outbox = outbox;
    }

    /**
     * Шаг 2 саги: создание рейса. Идемпотентно по offerId — повторный вызов возвращает уже созданный рейс.
     * Занятость ТС проверяет частичный уникальный индекс ux_trips_active_vehicle.
     */
    @Transactional
    public Trip createForSaga(CreateTripCommand c) {
        return trips.findByOfferId(c.offerId()).orElseGet(() -> {
            try {
                Trip trip = trips.saveAndFlush(new Trip(c.orderId(), c.offerId(), c.orderNumber(), c.shipperCompanyId(),
                        c.shipperCompanyName(), c.carrierCompanyId(), c.carrierCompanyName(), c.vehicleId(), c.vehiclePlate(),
                        c.vehicleModel(), c.fromCity(), c.toCity(), c.cargoSummary(), c.price(), c.plannedStart(), c.plannedEnd()));
                history.save(new TripStatusHistory(trip.getId(), null, TripStatus.PLANNED, null, "система",
                        "рейс создан сагой назначения"));
                return trip;
            } catch (DataIntegrityViolationException e) {
                String msg = String.valueOf(e.getMostSpecificCause().getMessage());
                if (msg.contains("ux_trips_active_vehicle")) {
                    throw new ApiException(ErrorCode.VEHICLE_BUSY, "Транспортное средство уже назначено на активный рейс");
                }
                throw e;
            }
        });
    }

    /** Компенсация шага 2 саги. Повторный вызов для отменённого рейса ничего не меняет. */
    @Transactional
    public Trip cancelForSaga(UUID tripId) {
        Trip trip = find(tripId);
        if (trip.getStatus() != TripStatus.CANCELLED) {
            TripStatus previous = trip.cancelBySystem();
            history.save(new TripStatusHistory(trip.getId(), previous, TripStatus.CANCELLED, null, "система",
                    "компенсация саги назначения"));
        }
        return trip;
    }

    @Transactional
    public Trip changeStatus(UUID tripId, TripStatus target, String comment, UserContext ctx) {
        Trip trip = find(tripId);
        checkAccess(trip, ctx);
        if (ctx.hasRole(Role.CARRIER)) {
            ctx.requireCompany(trip.getCarrierCompanyId());
        }
        TripStatus previous = trip.changeStatus(target, ctx.role());
        history.save(new TripStatusHistory(trip.getId(), previous, target, ctx.userId(), ctx.userName(), comment));
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("tripId", trip.getId());
        event.put("orderId", trip.getOrderId());
        event.put("orderNumber", trip.getOrderNumber());
        event.put("previousStatus", previous);
        event.put("status", target);
        event.put("comment", comment);
        event.put("shipperCompanyId", trip.getShipperCompanyId());
        event.put("carrierCompanyId", trip.getCarrierCompanyId());
        event.put("fromCity", trip.getFromCity());
        event.put("toCity", trip.getToCity());
        outbox.publish(trip.getId(), "TripStatusChanged", event);
        log.info("рейс {}: {} → {}", trip.getOrderNumber(), previous, target);
        return trip;
    }

    @Transactional
    public Checkpoint addCheckpoint(UUID tripId, CheckpointRequest req, UserContext ctx) {
        ctx.requireRole(Role.CARRIER);
        Trip trip = find(tripId);
        ctx.requireCompany(trip.getCarrierCompanyId());
        if (!TripStatus.ACTIVE.contains(trip.getStatus()) || trip.getStatus() == TripStatus.PLANNED) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION, "Контрольные точки отмечаются только во время перевозки");
        }
        return checkpoints.save(new Checkpoint(trip.getId(), req.lat(), req.lon(), req.note()));
    }

    @Transactional(readOnly = true)
    public Page<Trip> list(TripStatus status, UserContext ctx, Pageable pageable) {
        Specification<Trip> spec = (root, q, cb) -> cb.conjunction();
        switch (ctx.role()) {
            case SHIPPER -> spec = spec.and((root, q, cb) -> cb.equal(root.get("shipperCompanyId"), ctx.companyId()));
            case CARRIER -> spec = spec.and((root, q, cb) -> cb.equal(root.get("carrierCompanyId"), ctx.companyId()));
            default -> { }
        }
        if (status != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("status"), status));
        }
        return trips.findAll(spec, pageable);
    }

    @Transactional(readOnly = true)
    public Trip get(UUID id, UserContext ctx) {
        Trip trip = find(id);
        checkAccess(trip, ctx);
        return trip;
    }

    @Transactional(readOnly = true)
    public Trip byOrder(UUID orderId, UserContext ctx) {
        Trip trip = trips.findFirstByOrderIdAndStatusNot(orderId, TripStatus.CANCELLED)
                .orElseThrow(() -> ApiException.notFound("Рейс по заявке"));
        checkAccess(trip, ctx);
        return trip;
    }

    @Transactional(readOnly = true)
    public Map<TripStatus, Long> stats(UserContext ctx) {
        ctx.requireRole(Role.DISPATCHER, Role.ADMIN);
        Map<TripStatus, Long> result = new EnumMap<>(TripStatus.class);
        for (TripStatus s : TripStatus.values()) {
            result.put(s, 0L);
        }
        trips.countByStatus().forEach(r -> result.put((TripStatus) r[0], (Long) r[1]));
        return result;
    }

    /** Отметка о подписании накладной (событие DocumentSigned от Document Service). */
    @Transactional
    public void markWaybillSigned(UUID tripId) {
        trips.findById(tripId).ifPresent(Trip::markWaybillSigned);
    }

    public Trip find(UUID id) {
        return trips.findById(id).orElseThrow(() -> ApiException.notFound("Рейс"));
    }

    private void checkAccess(Trip trip, UserContext ctx) {
        if (!ctx.hasRole(Role.DISPATCHER, Role.ADMIN) && !trip.isParticipant(ctx.companyId())) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Нет доступа к рейсу");
        }
    }
}
