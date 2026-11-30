package ru.tms.tools;

import tools.jackson.databind.JsonNode;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static ru.tms.tools.Demo.*;

/**
 * Наполнение системы демонстрационными данными через API Gateway (запуск после старта всех сервисов).
 * Создаёт учётные записи всех ролей, автопарк и заявки в разных статусах. Повторный запуск ничего не меняет.
 */
public class DemoDataSeeder {
    private final ApiClient api = ApiClient.fromEnv();

    public static void main(String[] args) {
        new DemoDataSeeder().run();
    }

    private String account(Map<String, Object> req) {
        ApiClient.Response r = null;
        // ожидание готовности шлюза и Identity Service после одновременного запуска всех сервисов
        for (int attempt = 0; attempt < 60; attempt++) {
            try {
                r = api.call("POST", "/api/auth/register", req, null);
                if (r.status() != 503 && r.status() != 502) {
                    break;
                }
            } catch (IllegalStateException e) {
                r = null;
            }
            System.out.println("  ожидание запуска сервисов…");
            try {
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (r.status() == 201) {
            return r.body().get("token").asString();
        }
        return api.login((String) req.get("email"), PASSWORD);
    }

    void run() {
        System.out.println("Создание демонстрационных данных через " + System.getenv().getOrDefault("TMS_API_URL", "http://localhost:8080"));
        String shipper = account(Demo.account("shipper@demo.ru", "Петров Алексей Николаевич", "+7 916 123-45-67", "SHIPPER",
                company("ООО «СтройМатериалы»", "7701234567", "Москва, ул. Складочная, 1")));
        String carrier = account(Demo.account("carrier@demo.ru", "Иванов Сергей Петрович", "+7 903 765-43-21", "CARRIER",
                company("ООО «ТрансЛайн»", "7709876543", "Москва, Варшавское ш., 125")));
        String dispatcher = account(Demo.account("dispatcher@demo.ru", "Сидорова Анна Викторовна", "+7 495 111-22-33", "DISPATCHER", null));

        if (api.ok("GET", "/api/orders?size=1", null, shipper).get("totalElements").asLong() > 0) {
            System.out.println("Демонстрационные данные уже созданы — пропуск.");
            return;
        }

        List<String> vehicles = new ArrayList<>();
        for (Map<String, Object> v : List.of(
                Map.<String, Object>of("plateNumber", "А123ВС77", "model", "КАМАЗ 65207", "bodyType", "TENT", "capacityKg", 20000, "volumeM3", 82),
                Map.<String, Object>of("plateNumber", "Е456КХ77", "model", "MAN TGX 18.440", "bodyType", "REFRIGERATOR", "capacityKg", 18000, "volumeM3", 76),
                Map.<String, Object>of("plateNumber", "М789ОР50", "model", "Volvo FH 460", "bodyType", "TENT", "capacityKg", 22000, "volumeM3", 90))) {
            vehicles.add(api.ok("POST", "/api/vehicles", v, carrier).get("id").asString());
        }

        // 1. Выполненная перевозка: Нижний Новгород → Самара
        String done = create(shipper, order("Нижний Новгород", "Самара", -6, "Плитка керамическая", "BUILDING", 16000, 30, "паллеты", 78000, null), true);
        Trip t1 = assign(shipper, carrier, done, vehicles.get(2), 76000, null);
        status(carrier, t1.id, "LOADING", null);
        signWaybill(carrier, dispatcher, t1);
        status(carrier, t1.id, "IN_TRANSIT", null);
        checkpoint(carrier, t1.id, "Казань", "Казань, трасса М-7");
        status(carrier, t1.id, "UNLOADING", null);
        status(carrier, t1.id, "DELIVERED", "груз принят без замечаний");
        status(dispatcher, t1.id, "CLOSED", "документы проверены");

        // 2. Рейс в пути: Екатеринбург → Челябинск
        String inTransit = create(shipper, order("Екатеринбург", "Челябинск", -1, "Металлопрокат (арматура А500С)", "METAL", 19500, 14, "пачки", 54000, null), true);
        Trip t2 = assign(shipper, carrier, inTransit, vehicles.get(0), 52000, null);
        status(carrier, t2.id, "LOADING", null);
        signWaybill(carrier, dispatcher, t2);
        status(carrier, t2.id, "IN_TRANSIT", null);
        checkpoint(carrier, t2.id, "Екатеринбург", "Выезд со склада");

        // 3. Перевозчик назначен, рейс запланирован: Санкт-Петербург → Москва
        String planned = create(shipper, order("Санкт-Петербург", "Москва", 2, "Продукты питания (охлаждённые)", "FOOD", 12000, 40, "коробки", 68000, "Температурный режим +2…+6 °C"), true);
        assign(shipper, carrier, planned, vehicles.get(1), 66000, null);

        // 4. Опубликованная заявка с откликом: Москва → Казань
        String published = create(shipper, order("Москва", "Казань", 4, "Кирпич облицовочный", "BUILDING", 18000, 22, "поддоны", 95000, "Погрузка краном, нужен боковой доступ"), true);
        api.ok("POST", "/api/orders/" + published + "/offers", Map.of("vehicleId", vehicles.get(2),
                "proposedPrice", Map.of("amount", 92000), "comment", "Готовы подать машину накануне вечером"), carrier);

        // 5. Опубликованная заявка без откликов: Ростов-на-Дону → Краснодар
        create(shipper, order("Ростов-на-Дону", "Краснодар", 5, "Оборудование для пекарни", "EQUIPMENT", 6000, 28, "ящики", 42000, null), true);

        // 6. Черновик: Москва → Воронеж
        create(shipper, order("Москва", "Воронеж", 8, "Строительные смеси", "BUILDING", 20000, 18, "мешки на паллетах", 61000, null), false);

        System.out.println("Готово. Учётные записи (пароль " + PASSWORD + "):");
        System.out.println("  shipper@demo.ru    — грузовладелец (ООО «СтройМатериалы»)");
        System.out.println("  carrier@demo.ru    — перевозчик (ООО «ТрансЛайн»)");
        System.out.println("  dispatcher@demo.ru — диспетчер");
        System.out.println("  admin@demo.ru      — администратор");
    }

    record Trip(String id, String waybillId) {
    }

    private String create(String token, Map<String, Object> order, boolean publish) {
        String id = api.ok("POST", "/api/orders", order, token).get("id").asString();
        if (publish) {
            api.ok("POST", "/api/orders/" + id + "/publish", null, token);
        }
        return id;
    }

    private Trip assign(String shipper, String carrier, String orderId, String vehicleId, double price, String comment) {
        String offerId = api.ok("POST", "/api/orders/" + orderId + "/offers",
                Map.of("vehicleId", vehicleId, "proposedPrice", Map.of("amount", price)), carrier).get("id").asString();
        api.ok("POST", "/api/offers/" + offerId + "/accept", null, shipper);
        JsonNode card = api.ok("GET", "/api/composite/orders/" + orderId, null, shipper);
        String tripId = card.get("trip").get("id").asString();
        String waybill = null;
        for (JsonNode d : card.get("documents")) {
            if ("WAYBILL".equals(d.get("type").asString())) {
                waybill = d.get("id").asString();
            }
        }
        return new Trip(tripId, waybill);
    }

    private void status(String token, String tripId, String status, String comment) {
        api.ok("POST", "/api/trips/" + tripId + "/status", comment == null ? Map.of("status", status)
                : Map.of("status", status, "comment", comment), token);
    }

    private void signWaybill(String carrier, String dispatcher, Trip trip) {
        ApiClient.Response up = api.upload("/api/trips/" + trip.id() + "/documents?type=WAYBILL", "nakladnaya-skan.pdf",
                "application/pdf", ApiClient.samplePdf(), carrier);
        if (up.status() != 201) {
            throw new IllegalStateException("загрузка накладной: " + up.raw());
        }
        api.ok("POST", "/api/documents/" + trip.waybillId() + "/sign", null, dispatcher);
        ApiClient.await("подписание накладной (событие DocumentSigned)",
                () -> api.ok("GET", "/api/trips/" + trip.id(), null, carrier).get("waybillSigned").asBoolean(),
                Duration.ofSeconds(30));
    }

    private void checkpoint(String carrier, String tripId, String city, String note) {
        double[] c = CITIES.get(city);
        api.ok("POST", "/api/trips/" + tripId + "/checkpoints", Map.of("lat", c[0], "lon", c[1], "note", note), carrier);
    }
}
