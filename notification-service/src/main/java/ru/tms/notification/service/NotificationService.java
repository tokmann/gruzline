package ru.tms.notification.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import ru.tms.common.error.ApiException;
import ru.tms.common.error.ErrorCode;
import ru.tms.common.events.EventEnvelope;
import ru.tms.common.events.InboxGuard;
import ru.tms.common.security.UserContext;
import ru.tms.notification.domain.Notification;
import ru.tms.notification.repository.NotificationRepository;
import ru.tms.notification.service.IdentityLookup.Recipient;
import ru.tms.notification.service.NotificationTemplates.Message;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notifications;
    private final InboxGuard inbox;
    private final IdentityLookup identity;
    private final ObjectProvider<JavaMailSender> mail;
    private final String mailFrom;

    public NotificationService(NotificationRepository notifications, InboxGuard inbox, IdentityLookup identity,
                               ObjectProvider<JavaMailSender> mail, @Value("${tms.mail.from:noreply@gruzline.local}") String mailFrom) {
        this.notifications = notifications;
        this.inbox = inbox;
        this.identity = identity;
        this.mail = mail;
        this.mailFrom = mailFrom;
    }

    /** Обработка события: получатели определяются по шаблону, уведомления сохраняются, письма уходят после фиксации. */
    @Transactional
    public int handle(EventEnvelope event) {
        if (!inbox.firstDelivery(event.eventId())) {
            log.info("событие {} уже обработано — пропуск", event.eventId());
            return 0;
        }
        Map<UUID, Recipient> sentTo = new LinkedHashMap<>();
        List<Runnable> emails = new ArrayList<>();
        for (Message m : NotificationTemplates.render(event.type(), event.payload())) {
            for (Recipient r : recipients(m.audience(), event)) {
                notifications.save(new Notification(r.id(), event.type(), m.title(), m.body(), m.link(), event.eventId()));
                sentTo.put(r.id(), r);
                emails.add(() -> sendEmail(r, m));
            }
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    emails.forEach(Runnable::run);
                }
            });
        }
        log.info("событие {}: создано уведомлений — {}", event.type(), sentTo.size());
        return sentTo.size();
    }

    private List<Recipient> recipients(NotificationTemplates.Audience audience, EventEnvelope e) {
        return switch (audience) {
            case SHIPPER -> identity.byCompany(uuid(e, "shipperCompanyId"));
            case CARRIER -> identity.byCompany(uuid(e, "carrierCompanyId"));
            case DISPATCHERS -> identity.byRole("DISPATCHER");
        };
    }

    private static UUID uuid(EventEnvelope e, String field) {
        var n = e.payload().get(field);
        return n == null || n.isNull() ? null : UUID.fromString(n.asString());
    }

    private void sendEmail(Recipient r, Message m) {
        JavaMailSender sender = mail.getIfAvailable();
        if (sender == null) {
            log.info("e-mail (SMTP не настроен) → {}: {}", r.email(), m.title());
            return;
        }
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(mailFrom);
            msg.setTo(r.email());
            msg.setSubject("ГрузЛайн: " + m.title());
            msg.setText(m.body());
            sender.send(msg);
        } catch (Exception ex) {
            log.warn("письмо {} не отправлено: {}", r.email(), ex.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public List<Notification> list(UserContext ctx, boolean unreadOnly, int size) {
        var page = PageRequest.of(0, Math.min(size, 100));
        return unreadOnly ? notifications.findByUserIdAndReadAtIsNullOrderByCreatedAtDesc(ctx.userId(), page)
                : notifications.findByUserIdOrderByCreatedAtDesc(ctx.userId(), page);
    }

    @Transactional(readOnly = true)
    public long unreadCount(UserContext ctx) {
        return notifications.countByUserIdAndReadAtIsNull(ctx.userId());
    }

    @Transactional
    public Notification markRead(UUID id, UserContext ctx) {
        Notification n = notifications.findById(id).orElseThrow(() -> ApiException.notFound("Уведомление"));
        if (!n.getUserId().equals(ctx.userId())) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Чужое уведомление");
        }
        n.markRead();
        return n;
    }

    @Transactional
    public int markAllRead(UserContext ctx) {
        return notifications.markAllRead(ctx.userId(), Instant.now());
    }

    /** Хранение уведомлений ограничено 90 днями (в PostgreSQL нет TTL-индексов — удаление по расписанию). */
    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void cleanup() {
        int removed = notifications.deleteOlderThan(Instant.now().minus(Duration.ofDays(90)));
        log.info("удалено устаревших уведомлений: {}", removed);
    }
}
