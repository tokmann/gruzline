package ru.tms.common.outbox;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface OutboxRepository extends JpaRepository<OutboxEvent, UUID> {

    /**
     * Пачка неотправленных событий. FOR UPDATE SKIP LOCKED блокирует выбранные строки до конца транзакции
     * и пропускает строки, уже заблокированные другой репликой сервиса.
     */
    @Query(value = """
            SELECT * FROM outbox
            WHERE processed_at IS NULL AND (next_attempt_at IS NULL OR next_attempt_at <= now())
            ORDER BY created_at
            LIMIT :limit
            FOR UPDATE SKIP LOCKED""", nativeQuery = true)
    List<OutboxEvent> lockPending(@Param("limit") int limit);
}
