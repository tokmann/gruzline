package ru.tms.tools;

import ru.tms.tools.ApiClient.Response;
import tools.jackson.databind.JsonNode;

import java.util.Map;
import java.util.UUID;

import static ru.tms.tools.Demo.*;

/**
 * Демонстрация компенсирующих транзакций саги. Запускается, когда Document Service работает
 * с переменной окружения FAIL_WAYBILL_CREATION=true (шаг 3 саги завершается ошибкой).
 */
public class SagaFailureScenario {
    public static void main(String[] args) {
        ApiClient api = ApiClient.fromEnv();
        String shipper = api.login("shipper@demo.ru", PASSWORD);
        String carrier = api.login("carrier@demo.ru", PASSWORD);
        String dispatcher = api.login("dispatcher@demo.ru", PASSWORD);

        String orderId = api.ok("POST", "/api/orders", order("Москва", "Тверь", 6, "Газобетонные блоки", "BUILDING", 15000, 25, "поддоны", 35000, null), shipper).get("id").asString();
        api.ok("POST", "/api/orders/" + orderId + "/publish", null, shipper);
        // Отдельное ТС исключает случайный VEHICLE_BUSY из-за ранее созданных демо-рейсов.
        String suffix = UUID.randomUUID().toString().substring(0, 7).toUpperCase();
        String vehicleId = api.ok("POST", "/api/vehicles", Map.of("plateNumber", "САГА-" + suffix,
                "model", "КАМАЗ 5490", "bodyType", "TENT", "capacityKg", 20000, "volumeM3", 86), carrier)
                .get("id").asString();
        String offerId = api.ok("POST", "/api/orders/" + orderId + "/offers", Map.of("vehicleId", vehicleId, "proposedPrice", Map.of("amount", 34000)), carrier).get("id").asString();

        Response r = api.call("POST", "/api/offers/" + offerId + "/accept", null, shipper);
        System.out.println("Ответ на принятие отклика: " + r.status() + " " + r.code());
        JsonNode order = api.ok("GET", "/api/orders/" + orderId, null, shipper);
        JsonNode offer = api.ok("GET", "/api/orders/" + orderId + "/offers", null, shipper).get(0);
        boolean tripCancelled = cancelledTripExists(api, dispatcher, orderId);
        System.out.println("Статус заявки после компенсации:  " + order.get("status").asString());
        System.out.println("Статус отклика после компенсации: " + offer.get("status").asString());
        System.out.println("Рейс отменён компенсацией шага 2: " + (tripCancelled ? "да" : "нет"));
        boolean ok = r.status() == 503 && "ASSIGNMENT_FAILED".equals(r.code()) && "PUBLISHED".equals(order.get("status").asString())
                && "REJECTED".equals(offer.get("status").asString()) && tripCancelled;
        System.out.println(ok ? "✔ Компенсации саги выполнены корректно" : "✘ Ожидаемое поведение не подтверждено");
        System.exit(ok ? 0 : 1);
    }

    private static boolean cancelledTripExists(ApiClient api, String dispatcher, String orderId) {
        for (int page = 0; ; page++) {
            JsonNode cancelled = api.ok("GET", "/api/trips?status=CANCELLED&size=100&page=" + page, null, dispatcher);
            for (JsonNode trip : cancelled.get("items")) {
                if (orderId.equals(trip.get("orderId").asString())) {
                    return true;
                }
            }
            if (page + 1 >= cancelled.get("totalPages").asInt()) {
                return false;
            }
        }
    }
}
