package ru.tms.common.error;

import org.springframework.http.HttpStatus;

/** Машиночитаемые коды ошибок API (поле code в ответе Problem Details). */
public enum ErrorCode {
    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Некорректные данные запроса"),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "Требуется аутентификация"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "Доступ запрещён"),
    NOT_FOUND(HttpStatus.NOT_FOUND, "Объект не найден"),
    CONFLICT(HttpStatus.CONFLICT, "Конфликт изменений"),
    INVALID_TRANSITION(HttpStatus.CONFLICT, "Недопустимый переход статуса"),
    VEHICLE_BUSY(HttpStatus.CONFLICT, "Транспортное средство занято"),
    TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "Слишком много запросов"),
    ASSIGNMENT_FAILED(HttpStatus.SERVICE_UNAVAILABLE, "Перевозчик не назначен"),
    SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "Сервис временно недоступен"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Внутренняя ошибка сервиса");

    private final HttpStatus status;
    private final String title;

    ErrorCode(HttpStatus status, String title) {
        this.status = status;
        this.title = title;
    }

    public HttpStatus status() {
        return status;
    }

    public String title() {
        return title;
    }
}
