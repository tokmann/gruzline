package ru.tms.notification.service;

import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Шаблоны уведомлений: кому и что сообщить о доменном событии. */
public final class NotificationTemplates {

    public enum Audience { SHIPPER, CARRIER, DISPATCHERS }

    public record Message(Audience audience, String title, String body, String link) {
    }

    private static final Map<String, String> TRIP_STATUS = Map.of(
            "LOADING", "погрузка", "IN_TRANSIT", "в пути", "DELAYED", "задержка в пути", "UNLOADING", "разгрузка",
            "DELIVERED", "груз доставлен", "CLOSED", "рейс закрыт", "CANCELLED", "рейс отменён");

    private NotificationTemplates() {
    }

    public static List<Message> render(String type, JsonNode p) {
        List<Message> result = new ArrayList<>();
        String number = text(p, "number", text(p, "orderNumber", ""));
        String route = text(p, "fromCity", "") + " → " + text(p, "toCity", "");
        switch (type) {
            case "OrderPublished" -> result.add(new Message(Audience.SHIPPER, "Заявка опубликована",
                    "Заявка " + number + " (" + route + ") доступна перевозчикам на бирже", "#/orders/" + text(p, "orderId", "")));
            case "OfferCreated" -> result.add(new Message(Audience.SHIPPER, "Новый отклик",
                    text(p, "carrierCompanyName", "Перевозчик") + " откликнулся на заявку " + number + ": "
                            + money(p.get("proposedPrice")), "#/orders/" + text(p, "orderId", "")));
            case "OrderAssigned" -> {
                result.add(new Message(Audience.CARRIER, "Вас выбрали перевозчиком",
                        "Заявка " + number + " (" + route + "): рейс запланирован", "#/trips/" + text(p, "tripId", "")));
                result.add(new Message(Audience.SHIPPER, "Перевозчик назначен",
                        text(p, "carrierCompanyName", "Перевозчик") + " выполнит перевозку по заявке " + number,
                        "#/orders/" + text(p, "orderId", "")));
            }
            case "OrderCancelled" -> result.add(new Message(Audience.SHIPPER, "Заявка отменена",
                    "Заявка " + number + " отменена", "#/orders/" + text(p, "orderId", "")));
            case "TripStatusChanged" -> {
                String status = text(p, "status", "");
                String title = "Рейс " + number + ": " + TRIP_STATUS.getOrDefault(status, status);
                String comment = text(p, "comment", "");
                String body = route + (comment.isBlank() ? "" : ". " + comment);
                String link = "#/trips/" + text(p, "tripId", "");
                result.add(new Message(Audience.SHIPPER, title, body, link));
                result.add(new Message(Audience.CARRIER, title, body, link));
                if (status.equals("DELAYED") || status.equals("DELIVERED")) {
                    result.add(new Message(Audience.DISPATCHERS, title, body, link));
                }
            }
            case "DocumentUploaded" -> result.add(new Message(Audience.DISPATCHERS, "Загружен документ",
                    "Скан документа " + text(p, "number", "") + " ожидает проверки и подписания", "#/trips/" + text(p, "tripId", "")));
            case "DocumentSigned" -> result.add(new Message(Audience.CARRIER, "Накладная подписана",
                    "Транспортная накладная " + text(p, "number", "") + " подписана — можно начинать перевозку",
                    "#/trips/" + text(p, "tripId", "")));
            default -> {
            }
        }
        return result;
    }

    private static String text(JsonNode p, String field, String fallback) {
        JsonNode n = p.get(field);
        return n == null || n.isNull() ? fallback : n.asString();
    }

    private static String money(JsonNode n) {
        if (n == null || n.isNull()) {
            return "";
        }
        return String.format("%,.0f ₽", n.asDouble()).replace(',', ' ');
    }
}
