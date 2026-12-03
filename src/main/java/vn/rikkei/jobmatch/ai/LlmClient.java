package vn.rikkei.jobmatch.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import vn.rikkei.jobmatch.common.BusinessException;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Component
public class LlmClient {
    private final ObjectMapper mapper;
    private final String baseUrl;
    private final String apiKey;
    private final String model;
    private final Duration timeout;
    private final HttpClient http;

    public LlmClient(ObjectMapper mapper, @Value("${llm.base-url}") String baseUrl,
                     @Value("${llm.api-key}") String apiKey, @Value("${llm.model}") String model,
                     @Value("${llm.timeout-seconds}") int timeoutSeconds) {
        this.mapper = mapper;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.apiKey = apiKey;
        this.model = model;
        this.timeout = Duration.ofSeconds(Math.max(1, timeoutSeconds));
        this.http = HttpClient.newBuilder().connectTimeout(timeout).build();
    }

    public String model() { return model; }

    public String complete(String system, String user) {
        if (apiKey.isBlank()) throw unavailable();
        try {
            String body = mapper.writeValueAsString(Map.of("model", model, "temperature", 0.2,
                    "messages", List.of(Map.of("role", "system", "content", system),
                            Map.of("role", "user", "content", user))));
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
                    .timeout(timeout).header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)).build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() == 429) {
                Thread.sleep(retryDelay(response.headers().firstValue("Retry-After").orElse("1")));
                response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            }
            if (response.statusCode() < 200 || response.statusCode() >= 300) throw unavailable();
            // A successful HTTP response with a malformed envelope is bad model output.
            try {
                var envelope = mapper.readTree(response.body());
                if (envelope == null) return "";
                var content = envelope.path("choices").path(0).path("message").path("content");
                return content.isTextual() ? content.textValue() : "";
            } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
                return "";
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw unavailable();
        } catch (IOException | IllegalArgumentException ex) {
            // Never expose provider response, credentials or transport exception messages.
            throw unavailable();
        }
    }

    private long retryDelay(String value) {
        try {
            return (long) (Math.max(0, Math.min(3, Double.parseDouble(value))) * 1000);
        } catch (NumberFormatException ex) {
            try {
                long millis = Duration.between(Instant.now(), ZonedDateTime.parse(value,
                        DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()).toMillis();
                return Math.max(0, Math.min(3000, millis));
            } catch (java.time.DateTimeException ignored) {
                return 1000;
            }
        }
    }

    private BusinessException unavailable() {
        return new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "AI_UNAVAILABLE", "Dịch vụ AI tạm thời không phản hồi");
    }
}
