package ru.tms.notification.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.tms.notification.service.NotificationTemplates.Audience;
import ru.tms.notification.service.NotificationTemplates.Message;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Шаблоны уведомлений")
class NotificationTemplatesTest {
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    @DisplayName("OrderAssigned: уведомляются перевозчик и грузовладелец")
    void orderAssigned() {
        List<Message> m = NotificationTemplates.render("OrderAssigned", json.readTree(
                "{\"number\":\"ORD-2026-000003\",\"fromCity\":\"Москва\",\"toCity\":\"Казань\",\"tripId\":\"t1\",\"carrierCompanyName\":\"ООО «ТрансЛайн»\"}"));
        assertThat(m).extracting(Message::audience).containsExactly(Audience.CARRIER, Audience.SHIPPER);
        assertThat(m.get(1).body()).contains("ООО «ТрансЛайн»", "ORD-2026-000003");
        assertThat(m.getFirst().link()).isEqualTo("#/trips/t1");
    }

    @Test
    @DisplayName("задержка рейса дополнительно уведомляет диспетчеров")
    void delayedNotifiesDispatchers() {
        List<Message> m = NotificationTemplates.render("TripStatusChanged",
                json.readTree("{\"orderNumber\":\"ORD-2026-000002\",\"status\":\"DELAYED\",\"comment\":\"пробка\"}"));
        assertThat(m).extracting(Message::audience).contains(Audience.DISPATCHERS);
        assertThat(m.getFirst().title()).isEqualTo("Рейс ORD-2026-000002: задержка в пути");
    }

    @Test
    @DisplayName("неизвестное событие не порождает уведомлений")
    void unknownEvent() {
        assertThat(NotificationTemplates.render("Something", json.readTree("{}"))).isEmpty();
    }
}
