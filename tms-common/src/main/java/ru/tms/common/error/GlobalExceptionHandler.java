package ru.tms.common.error;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.net.URI;
import java.util.List;
import java.util.Map;

/**
 * Единый формат ошибок всех сервисов — Problem Details (RFC 9457).
 * Стандартные поля дополнены машиночитаемым кодом code и идентификатором traceId.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ProblemDetail> handleApi(ApiException e, HttpServletRequest request) {
        return build(e.code(), e.getMessage(), request, null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidation(MethodArgumentNotValidException e, HttpServletRequest request) {
        List<Map<String, String>> errors = e.getBindingResult().getFieldErrors().stream()
                .map(fe -> Map.of("field", fe.getField(), "message", String.valueOf(fe.getDefaultMessage())))
                .toList();
        return build(ErrorCode.VALIDATION_ERROR, "Проверьте заполнение полей", request, errors);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ProblemDetail> handleUnreadable(Exception e, HttpServletRequest request) {
        return build(ErrorCode.VALIDATION_ERROR, "Тело или параметры запроса имеют неверный формат", request, null);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ProblemDetail> handleUploadSize(MaxUploadSizeExceededException e, HttpServletRequest request) {
        return build(ErrorCode.VALIDATION_ERROR, "Размер файла превышает 5 МБ", request, null);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ProblemDetail> handleOptimisticLock(ObjectOptimisticLockingFailureException e, HttpServletRequest request) {
        return build(ErrorCode.CONFLICT, "Объект изменён другим пользователем, обновите данные и повторите", request, null);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> handleIntegrity(DataIntegrityViolationException e, HttpServletRequest request) {
        log.warn("нарушение ограничения целостности: {}", e.getMostSpecificCause().getMessage());
        return build(ErrorCode.CONFLICT, "Операция нарушает ограничение целостности данных", request, null);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> handleNoResource(NoResourceFoundException e, HttpServletRequest request) {
        return build(ErrorCode.NOT_FOUND, "Ресурс не найден", request, null);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleMethod(HttpRequestMethodNotSupportedException e, HttpServletRequest request) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.METHOD_NOT_ALLOWED, e.getMessage());
        pd.setProperty("code", "METHOD_NOT_ALLOWED");
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(pd);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleOther(Exception e, HttpServletRequest request) {
        log.error("необработанная ошибка", e);
        // подробности внутренних ошибок клиенту не передаются
        return build(ErrorCode.INTERNAL_ERROR, "Внутренняя ошибка сервиса", request, null);
    }

    private ResponseEntity<ProblemDetail> build(ErrorCode code, String detail, HttpServletRequest request, Object errors) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(code.status(), detail);
        pd.setType(URI.create("https://tms.example/problems/" + code.name().toLowerCase().replace('_', '-')));
        pd.setTitle(code.title());
        pd.setInstance(URI.create(request.getRequestURI()));
        pd.setProperty("code", code.name());
        pd.setProperty("traceId", MDC.get("traceId"));
        if (errors != null) {
            pd.setProperty("errors", errors);
        }
        return ResponseEntity.status(code.status()).body(pd);
    }
}
