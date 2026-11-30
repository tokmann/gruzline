package ru.tms.tools;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

/** Минимальный HTTP-клиент REST API через API Gateway. */
public class ApiClient {
    public static final JsonMapper JSON = JsonMapper.builder().build();

    public record Response(int status, JsonNode body, String raw, String location) {
        public String code() {
            return body != null && body.has("code") ? body.get("code").asString() : "";
        }
    }

    public static class ApiError extends RuntimeException {
        public final Response response;

        ApiError(String method, String path, Response r) {
            super(method + " " + path + " → " + r.status() + " " + r.raw());
            this.response = r;
        }
    }

    private final String baseUrl;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public ApiClient(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public static ApiClient fromEnv() {
        return new ApiClient(System.getenv().getOrDefault("TMS_API_URL", "http://localhost:8080"));
    }

    public Response call(String method, String path, Object body, String token) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(baseUrl + path)).timeout(Duration.ofSeconds(30));
            if (token != null) {
                b.header("Authorization", "Bearer " + token);
            }
            if (body != null) {
                b.header("Content-Type", "application/json");
                b.method(method, HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)));
            } else {
                b.method(method, HttpRequest.BodyPublishers.noBody());
            }
            return toResponse(http.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("запрос " + method + " " + path + " не выполнен: " + e.getMessage(), e);
        }
    }

    /** Вызов с ожиданием успешного ответа (2xx). */
    public JsonNode ok(String method, String path, Object body, String token) {
        Response r = call(method, path, body, token);
        if (r.status() / 100 != 2) {
            throw new ApiError(method, path, r);
        }
        return r.body();
    }

    /** Загрузка файла (multipart/form-data). */
    public Response upload(String path, String fileName, String contentType, byte[] content, String token) {
        try {
            String boundary = "----tms" + UUID.randomUUID();
            byte[] head = ("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + fileName
                    + "\"\r\nContent-Type: " + contentType + "\r\n\r\n").getBytes(StandardCharsets.UTF_8);
            byte[] tail = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);
            byte[] all = new byte[head.length + content.length + tail.length];
            System.arraycopy(head, 0, all, 0, head.length);
            System.arraycopy(content, 0, all, head.length, content.length);
            System.arraycopy(tail, 0, all, head.length + content.length, tail.length);
            HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .header("Authorization", "Bearer " + token)
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(all)).build();
            return toResponse(http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("загрузка не выполнена: " + e.getMessage(), e);
        }
    }

    private static Response toResponse(HttpResponse<String> resp) {
        String raw = resp.body();
        JsonNode node = null;
        if (raw != null && !raw.isBlank() && (raw.startsWith("{") || raw.startsWith("["))) {
            node = JSON.readTree(raw);
        }
        return new Response(resp.statusCode(), node, raw, resp.headers().firstValue("Location").orElse(null));
    }

    public String login(String email, String password) {
        return ok("POST", "/api/auth/login", java.util.Map.of("email", email, "password", password), null).get("token").asString();
    }

    /** Ожидание выполнения условия (события доставляются асинхронно через Outbox). */
    public static void await(String what, java.util.function.BooleanSupplier condition, Duration timeout) {
        long deadline = System.currentTimeMillis() + timeout.toMillis();
        while (System.currentTimeMillis() < deadline) {
            if (condition.getAsBoolean()) {
                return;
            }
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        throw new IllegalStateException("не дождались: " + what);
    }

    /** Небольшой корректный PDF-документ для демонстрации загрузки скана накладной. */
    public static byte[] samplePdf() {
        String pdf = "%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj\n"
                + "3 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 595 842]/Contents 4 0 R/Resources<</Font<</F1 5 0 R>>>>>>endobj\n"
                + "4 0 obj<</Length 58>>stream\nBT /F1 18 Tf 72 760 Td (Transportnaya nakladnaya - skan) Tj ET\nendstream endobj\n"
                + "5 0 obj<</Type/Font/Subtype/Type1/BaseFont/Helvetica>>endobj\ntrailer<</Root 1 0 R>>\n%%EOF\n";
        return pdf.getBytes(StandardCharsets.US_ASCII);
    }
}
