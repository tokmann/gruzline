package ru.tms.order.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.tms.order.domain.Order;
import ru.tms.order.domain.OrderStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Репозиторий заявок; реализацию формирует Spring Data JPA. */
public interface OrderRepository extends JpaRepository<Order, UUID>, JpaSpecificationExecutor<Order> {

    @Query(value = "SELECT nextval('order_number_seq')", nativeQuery = true)
    long nextNumber();

    List<Order> findByStatusAndUpdatedAtBefore(OrderStatus status, Instant before);

    /**
     * Биржа заявок: опубликованные заявки с фильтрами по городам и по расстоянию от точки погрузки
     * до перевозчика (расширение earthdistance, индекс GiST по ll_to_earth(lat, lon)).
     * Запрос возвращает идентификаторы; сами заявки загружаются затем одним запросом findAllById.
     */
    @Query(value = """
            SELECT o.id FROM orders o
            WHERE o.status = 'PUBLISHED'
              AND (CAST(:fromCity AS text) IS NULL OR EXISTS (SELECT 1 FROM route_points rp
                   WHERE rp.order_id = o.id AND rp.type = 'LOADING' AND rp.city ILIKE CONCAT(CAST(:fromCity AS text), '%')))
              AND (CAST(:toCity AS text) IS NULL OR EXISTS (SELECT 1 FROM route_points rp
                   WHERE rp.order_id = o.id AND rp.type = 'UNLOADING' AND rp.city ILIKE CONCAT(CAST(:toCity AS text), '%')))
              AND (CAST(:lat AS double precision) IS NULL OR EXISTS (SELECT 1 FROM route_points rp
                   WHERE rp.order_id = o.id AND rp.type = 'LOADING'
                     AND earth_box(ll_to_earth(:lat, :lon), :radiusM) @> ll_to_earth(rp.lat, rp.lon)
                     AND earth_distance(ll_to_earth(:lat, :lon), ll_to_earth(rp.lat, rp.lon)) <= :radiusM))
            ORDER BY o.loading_date""",
            countQuery = """
            SELECT count(*) FROM orders o
            WHERE o.status = 'PUBLISHED'
              AND (CAST(:fromCity AS text) IS NULL OR EXISTS (SELECT 1 FROM route_points rp
                   WHERE rp.order_id = o.id AND rp.type = 'LOADING' AND rp.city ILIKE CONCAT(CAST(:fromCity AS text), '%')))
              AND (CAST(:toCity AS text) IS NULL OR EXISTS (SELECT 1 FROM route_points rp
                   WHERE rp.order_id = o.id AND rp.type = 'UNLOADING' AND rp.city ILIKE CONCAT(CAST(:toCity AS text), '%')))
              AND (CAST(:lat AS double precision) IS NULL OR EXISTS (SELECT 1 FROM route_points rp
                   WHERE rp.order_id = o.id AND rp.type = 'LOADING'
                     AND earth_box(ll_to_earth(:lat, :lon), :radiusM) @> ll_to_earth(rp.lat, rp.lon)
                     AND earth_distance(ll_to_earth(:lat, :lon), ll_to_earth(rp.lat, rp.lon)) <= :radiusM))""",
            nativeQuery = true)
    Page<UUID> searchMarketIds(@Param("fromCity") String fromCity, @Param("toCity") String toCity,
                             @Param("lat") Double lat, @Param("lon") Double lon, @Param("radiusM") Double radiusM,
                             Pageable pageable);
}
