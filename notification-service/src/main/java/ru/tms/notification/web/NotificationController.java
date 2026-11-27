package ru.tms.notification.web;

import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.tms.common.events.EventEnvelope;
import ru.tms.common.security.UserContext;
import ru.tms.notification.domain.Notification;
import ru.tms.notification.service.NotificationService;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Tag(name = "Уведомления")
@RestController
public class NotificationController {
    public record NotificationResponse(UUID id, String type, String title, String body, String link, boolean read,
                                       Instant createdAt) {
        static NotificationResponse of(Notification n) {
            return new NotificationResponse(n.getId(), n.getType(), n.getTitle(), n.getBody(), n.getLink(),
                    n.getReadAt() != null, n.getCreatedAt());
        }
    }

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @Operation(summary = "Уведомления текущего пользователя")
    @GetMapping("/api/notifications")
    public List<NotificationResponse> list(@RequestParam(defaultValue = "false") boolean unreadOnly,
                                           @RequestParam(defaultValue = "20") int size, UserContext ctx) {
        return service.list(ctx, unreadOnly, size).stream().map(NotificationResponse::of).toList();
    }

    @Operation(summary = "Количество непрочитанных уведомлений")
    @GetMapping("/api/notifications/unread-count")
    public Map<String, Long> unread(UserContext ctx) {
        return Map.of("count", service.unreadCount(ctx));
    }

    @Operation(summary = "Отметить уведомление прочитанным")
    @PostMapping("/api/notifications/{id}/read")
    public NotificationResponse read(@PathVariable UUID id, UserContext ctx) {
        return NotificationResponse.of(service.markRead(id, ctx));
    }

    @Operation(summary = "Отметить все уведомления прочитанными")
    @PostMapping("/api/notifications/read-all")
    public Map<String, Integer> readAll(UserContext ctx) {
        return Map.of("updated", service.markAllRead(ctx));
    }

    @Hidden
    @PostMapping("/internal/events")
    public ResponseEntity<Void> event(@RequestBody EventEnvelope event) {
        service.handle(event);
        return ResponseEntity.accepted().build();
    }
}
