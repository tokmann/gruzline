package ru.tms.tools;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Общие данные для демонстрационного наполнения и сквозного сценария. */
final class Demo {
    static final String PASSWORD = "Demo1234!";
    static final ZoneId MSK = ZoneId.of("Europe/Moscow");

    static final Map<String, double[]> CITIES = Map.ofEntries(
            Map.entry("Москва", new double[]{55.7558, 37.6173}),
            Map.entry("Казань", new double[]{55.7963, 49.1088}),
            Map.entry("Санкт-Петербург", new double[]{59.9343, 30.3351}),
            Map.entry("Екатеринбург", new double[]{56.8389, 60.6057}),
            Map.entry("Челябинск", new double[]{55.1644, 61.4368}),
            Map.entry("Нижний Новгород", new double[]{56.2965, 43.9361}),
            Map.entry("Самара", new double[]{53.1959, 50.1002}),
            Map.entry("Ростов-на-Дону", new double[]{47.2357, 39.7015}),
            Map.entry("Краснодар", new double[]{45.0355, 38.9753}),
            Map.entry("Воронеж", new double[]{51.6608, 39.2003}),
            Map.entry("Тверь", new double[]{56.8587, 35.9176}));

    private Demo() {
    }

    static String day(int offset, int hour) {
        return LocalDate.now(MSK).plusDays(offset).atTime(LocalTime.of(hour, 0)).atZone(MSK).toInstant().toString();
    }

    static Map<String, Object> point(String type, String city, String address, String plannedAt) {
        double[] c = CITIES.get(city);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", type);
        m.put("city", city);
        m.put("address", address);
        m.put("lat", c[0]);
        m.put("lon", c[1]);
        m.put("plannedAt", plannedAt);
        return m;
    }

    static Map<String, Object> order(String from, String to, int startOffset, String cargo, String type, double weightKg,
                                     double volume, String packaging, double price, String comment) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("cargo", List.of(Map.of("name", cargo, "cargoType", type, "weightKg", weightKg, "volumeM3", volume, "packaging", packaging)));
        m.put("route", List.of(point("LOADING", from, "складской комплекс", day(startOffset, 8)),
                point("UNLOADING", to, "распределительный центр", day(startOffset + 1, 16))));
        m.put("loadingDate", day(startOffset, 8));
        m.put("deliveryDate", day(startOffset + 1, 16));
        m.put("price", Map.of("amount", price));
        if (comment != null) {
            m.put("comment", comment);
        }
        return m;
    }

    static Map<String, Object> company(String name, String inn, String address) {
        return Map.of("name", name, "inn", inn, "address", address);
    }

    static Map<String, Object> account(String email, String fullName, String phone, String role, Map<String, Object> company) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("email", email);
        m.put("password", PASSWORD);
        m.put("fullName", fullName);
        m.put("phone", phone);
        m.put("role", role);
        if (company != null) {
            m.put("company", company);
        }
        return m;
    }
}
