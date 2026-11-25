package ru.tms.order.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.tms.order.domain.Offer;
import ru.tms.order.domain.OfferStatus;

import java.util.List;
import java.util.UUID;

public interface OfferRepository extends JpaRepository<Offer, UUID> {
    List<Offer> findByOrderIdOrderByCreatedAt(UUID orderId);

    List<Offer> findByOrderIdAndCarrierCompanyIdOrderByCreatedAt(UUID orderId, UUID carrierCompanyId);

    List<Offer> findByCarrierCompanyIdOrderByCreatedAtDesc(UUID carrierCompanyId);

    List<Offer> findByOrderIdAndStatus(UUID orderId, OfferStatus status);

    boolean existsByOrderIdAndCarrierCompanyIdAndStatus(UUID orderId, UUID carrierCompanyId, OfferStatus status);

    boolean existsByOrderIdAndCarrierCompanyId(UUID orderId, UUID carrierCompanyId);
}
