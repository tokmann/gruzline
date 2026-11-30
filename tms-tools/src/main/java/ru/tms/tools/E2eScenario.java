package ru.tms.tools;

import ru.tms.tools.ApiClient.Response;
import tools.jackson.databind.JsonNode;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static ru.tms.tools.Demo.*;

/**
 * Сквозной сценарий через API Gateway: полный жизненный цикл перевозки, проверки безопасности,
 * бизнес-правил, асинхронных событий и компенсации саги. Код завершения 0 — все проверки пройдены.
 */
public class E2eScenario {
    private final ApiClient api = ApiClient.fromEnv();
    private int passed;
    private int failed;

    public static void main(String[] args) {
        System.exit(new E2eScenario().run() ? 0 : 1);
    }

    private void check(String name, boolean ok, String details) {
        if (ok) {
            passed++;
            System.out.printf("  ✔ %2d. %s%n", passed + failed, name);
        } else {
            failed++;
            System.out.printf("  ✘ %2d. %s — %s%n", passed + failed, name, details);
        }
    }

    private void expect(String name, Response r, int status, String code) {
        check(name, r.status() == status && (code == null || code.equals(r.code())), "получено " + r.status() + " " + r.raw());
    }

    boolean run() {
        System.out.println("Сквозной сценарий (E2E) через API Gateway");
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        String inn = String.valueOf(1000000000L + Math.abs(suffix.hashCode()) % 899999999L);
        String inn2 = String.valueOf(Long.parseLong(inn) + 1);

        // --- учётные записи и безопасность
        Response reg = api.call("POST", "/api/auth/register", Demo.account("e2e-shipper-" + suffix + "@demo.ru",
                "Е2Е Грузовладелец", null, "SHIPPER", company("ООО «Тест-Груз " + suffix + "»", inn, "Москва")), null);
        expect("регистрация грузовладельца с компанией → 201", reg, 201, null);
        String shipper = reg.body().get("token").asString();
        String carrier = api.call("POST", "/api/auth/register", Demo.account("e2e-carrier-" + suffix + "@demo.ru",
                "Е2Е Перевозчик", null, "CARRIER", company("ООО «Тест-Транс " + suffix + "»", inn2, "Тверь")), null)
                .body().get("token").asString();
        String dispatcher = api.login("dispatcher@demo.ru", PASSWORD);
        String admin = api.login("admin@demo.ru", PASSWORD);
        check("вход диспетчера и администратора", dispatcher != null && admin != null, "");

        expect("запрос без токена → 401 UNAUTHENTICATED", api.call("GET", "/api/orders", null, null), 401, "UNAUTHENTICATED");
        expect("неверный пароль → 401", api.call("POST", "/api/auth/login", Map.of("email", "dispatcher@demo.ru", "password", "wrong-pass"), null), 401, "UNAUTHENTICATED");
        expect("перевозчик создаёт заявку → 403 (RBAC на шлюзе)", api.call("POST", "/api/orders", Map.of(), carrier), 403, "FORBIDDEN");
        check("прямой вызов сервиса в обход шлюза → 403", directCall() == 403, "");
        expect("регистрация администратора через API запрещена → 403",
                api.call("POST", "/api/auth/register", Demo.account("x" + suffix + "@demo.ru", "X", null, "ADMIN", null), null), 403, "FORBIDDEN");

        // --- заявка
        Map<String, Object> bad = order("Тверь", "Казань", 3, "Тест", "OTHER", 1000, 5, "ящики", 10000, null);
        bad.put("route", List.of(((List<?>) bad.get("route")).getFirst()));
        expect("валидация: маршрут из одного пункта → 400 VALIDATION_ERROR", api.call("POST", "/api/orders", bad, shipper), 400, "VALIDATION_ERROR");

        Response created = api.call("POST", "/api/orders", order("Тверь", "Казань", 3, "Пиломатериалы", "BUILDING", 15000, 40, "пачки", 70000, null), shipper);
        expect("создание заявки → 201 Created + Location", created, 201, null);
        check("заголовок Location указывает на заявку", created.location() != null && created.location().endsWith(created.body().get("id").asString()), created.location());
        String orderId = created.body().get("id").asString();
        check("номер заявки ORD-ГГГГ-NNNNNN, статус DRAFT", created.body().get("number").asString().matches("ORD-\\d{4}-\\d{6}")
                && "DRAFT".equals(created.body().get("status").asString()), created.raw());
        api.ok("POST", "/api/orders/" + orderId + "/publish", null, shipper);
        expect("повторная публикация → 409 INVALID_TRANSITION", api.call("POST", "/api/orders/" + orderId + "/publish", null, shipper), 409, "INVALID_TRANSITION");

        // --- биржа (поиск по городу и по радиусу; earthdistance)
        JsonNode market = api.ok("GET", "/api/market/orders?fromCity=Твер", null, carrier);
        check("биржа: поиск по городу погрузки находит заявку", contains(market.get("items"), orderId), market.toString());
        JsonNode near = api.ok("GET", "/api/market/orders?lat=56.86&lon=35.90&radiusKm=50", null, carrier);
        JsonNode far = api.ok("GET", "/api/market/orders?lat=45.03&lon=38.97&radiusKm=50", null, carrier);
        check("биржа: поиск в радиусе 50 км (earthdistance)", contains(near.get("items"), orderId) && !contains(far.get("items"), orderId), "");

        // --- отклик и сага
        String v1 = api.ok("POST", "/api/vehicles", Map.of("plateNumber", "Т" + suffix.substring(0, 3).toUpperCase() + "ТТ69",
                "model", "КАМАЗ 5490", "bodyType", "TENT", "capacityKg", 20000, "volumeM3", 86), carrier).get("id").asString();
        Response offer = api.call("POST", "/api/orders/" + orderId + "/offers", Map.of("vehicleId", v1, "proposedPrice", Map.of("amount", 68000)), carrier);
        expect("отклик перевозчика → 201", offer, 201, null);
        expect("повторный отклик той же компании → 409 CONFLICT", api.call("POST", "/api/orders/" + orderId + "/offers",
                Map.of("vehicleId", v1, "proposedPrice", Map.of("amount", 67000)), carrier), 409, "CONFLICT");
        JsonNode assigned = api.ok("POST", "/api/offers/" + offer.body().get("id").asString() + "/accept", null, shipper);
        check("сага назначения: заявка ASSIGNED, рейс создан", "ASSIGNED".equals(assigned.get("status").asString())
                && !assigned.get("tripId").isNull(), assigned.toString());
        String tripId = assigned.get("tripId").asString();

        JsonNode card = api.ok("GET", "/api/composite/orders/" + orderId, null, shipper);
        check("API Composition: заявка + рейс + черновик накладной одним запросом", card.get("trip").get("id").asString().equals(tripId)
                && card.get("documents").size() == 1 && "DRAFT".equals(card.get("documents").get(0).get("status").asString()), card.toString());
        String waybillId = card.get("documents").get(0).get("id").asString();

        // --- жизненный цикл рейса
        api.ok("POST", "/api/trips/" + tripId + "/status", Map.of("status", "LOADING"), carrier);
        expect("в путь до подписания накладной → 409 (сторожевое условие)",
                api.call("POST", "/api/trips/" + tripId + "/status", Map.of("status", "IN_TRANSIT"), carrier), 409, "INVALID_TRANSITION");
        Response up = api.upload("/api/trips/" + tripId + "/documents?type=WAYBILL", "nakladnaya.pdf", "application/pdf", ApiClient.samplePdf(), carrier);
        check("загрузка скана накладной (multipart) → UPLOADED", up.status() == 201 && "UPLOADED".equals(up.body().get("status").asString()), up.raw());
        expect("перевозчик подписывает накладную → 403", api.call("POST", "/api/documents/" + waybillId + "/sign", null, carrier), 403, "FORBIDDEN");
        JsonNode signed = api.ok("POST", "/api/documents/" + waybillId + "/sign", null, dispatcher);
        check("диспетчер подписывает накладную → SIGNED", "SIGNED".equals(signed.get("status").asString()), signed.toString());
        ApiClient.await("waybillSigned", () -> api.ok("GET", "/api/trips/" + tripId, null, carrier).get("waybillSigned").asBoolean(), Duration.ofSeconds(30));
        check("событие DocumentSigned доставлено в Trip Service (Outbox)", true, "");
        api.ok("POST", "/api/trips/" + tripId + "/status", Map.of("status", "IN_TRANSIT"), carrier);
        Response cp = api.call("POST", "/api/trips/" + tripId + "/checkpoints", Map.of("lat", 56.32, "lon", 44.0, "note", "Нижний Новгород"), carrier);
        expect("контрольная точка маршрута → 201", cp, 201, null);
        api.ok("POST", "/api/trips/" + tripId + "/status", Map.of("status", "UNLOADING"), carrier);
        api.ok("POST", "/api/trips/" + tripId + "/status", Map.of("status", "DELIVERED"), carrier);
        expect("перевозчик закрывает рейс → 403 (переход только для диспетчера)",
                api.call("POST", "/api/trips/" + tripId + "/status", Map.of("status", "CLOSED"), carrier), 403, "FORBIDDEN");
        JsonNode closed = api.ok("POST", "/api/trips/" + tripId + "/status", Map.of("status", "CLOSED", "comment", "документы проверены"), dispatcher);
        check("диспетчер закрывает рейс; история статусов ведётся", "CLOSED".equals(closed.get("status").asString())
                && closed.get("history").size() >= 6, closed.get("history").toString());
        ApiClient.await("заявка COMPLETED", () -> "COMPLETED".equals(api.ok("GET", "/api/orders/" + orderId, null, shipper).get("status").asString()), Duration.ofSeconds(30));
        check("событие TripStatusChanged: заявка перешла в COMPLETED", true, "");

        // --- уведомления
        ApiClient.await("уведомления", () -> api.ok("GET", "/api/notifications/unread-count", null, shipper).get("count").asLong() >= 3, Duration.ofSeconds(30));
        JsonNode notes = api.ok("GET", "/api/notifications", null, shipper);
        check("уведомления грузовладельцу (новый отклик, перевозчик назначен, статусы рейса)",
                notes.toString().contains("Новый отклик") && notes.toString().contains("Перевозчик назначен"), notes.toString());

        // --- компенсация саги: транспортное средство занято
        String v2 = api.ok("POST", "/api/vehicles", Map.of("plateNumber", "Н" + suffix.substring(0, 3).toUpperCase() + "НН69",
                "model", "MAN TGS", "bodyType", "TENT", "capacityKg", 18000, "volumeM3", 80), carrier).get("id").asString();
        String a = publish(shipper, order("Тверь", "Москва", 5, "Мебель", "OTHER", 5000, 30, "коробки", 30000, null));
        String b = publish(shipper, order("Тверь", "Самара", 5, "Кабель", "OTHER", 7000, 20, "барабаны", 60000, null));
        String offerA = api.ok("POST", "/api/orders/" + a + "/offers", Map.of("vehicleId", v2, "proposedPrice", Map.of("amount", 30000)), carrier).get("id").asString();
        String offerB = api.ok("POST", "/api/orders/" + b + "/offers", Map.of("vehicleId", v2, "proposedPrice", Map.of("amount", 60000)), carrier).get("id").asString();
        api.ok("POST", "/api/offers/" + offerA + "/accept", null, shipper);
        expect("сага: ТС уже на другом рейсе → 409 VEHICLE_BUSY", api.call("POST", "/api/offers/" + offerB + "/accept", null, shipper), 409, "VEHICLE_BUSY");
        JsonNode orderB = api.ok("GET", "/api/orders/" + b, null, shipper);
        JsonNode offersB = api.ok("GET", "/api/orders/" + b + "/offers", null, shipper);
        check("компенсация: заявка снова PUBLISHED, отклик REJECTED", "PUBLISHED".equals(orderB.get("status").asString())
                && "REJECTED".equals(offersB.get(0).get("status").asString()), orderB.get("status") + " " + offersB);

        // --- выход
        api.ok("POST", "/api/auth/logout", null, shipper);
        expect("после выхода токен отозван (Redis) → 401", api.call("GET", "/api/users/me", null, shipper), 401, "UNAUTHENTICATED");

        System.out.printf("%nИтог: пройдено %d, не пройдено %d%n", passed, failed);
        return failed == 0;
    }

    private String publish(String token, Map<String, Object> order) {
        String id = api.ok("POST", "/api/orders", order, token).get("id").asString();
        api.ok("POST", "/api/orders/" + id + "/publish", null, token);
        return id;
    }

    private static boolean contains(JsonNode items, String id) {
        for (JsonNode n : items) {
            if (id.equals(n.get("id").asString())) {
                return true;
            }
        }
        return false;
    }

    /** Обращение к Order Service напрямую, минуя шлюз. */
    private static int directCall() {
        try {
            String url = System.getenv().getOrDefault("TMS_ORDER_URL", "http://localhost:8082") + "/api/orders";
            HttpResponse<String> r = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(url))
                    .header("X-User-Id", UUID.randomUUID().toString()).header("X-Role", "ADMIN").GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            return r.statusCode();
        } catch (Exception e) {
            return -1;
        }
    }
}
