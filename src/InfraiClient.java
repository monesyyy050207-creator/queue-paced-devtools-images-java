import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public final class InfraiClient {
    private final HttpClient http;
    private final String key;
    private final String baseUrl;

    public InfraiClient(String key, String baseUrl) {
        this.key = key;
        this.baseUrl = baseUrl;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    public String post(String path, String body, String requestId) throws IOException, InterruptedException {
        for (int attempt = 0; attempt < 4; attempt++) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(30))
                    .header("Authorization", "Bearer " + key)
                    .header("Content-Type", "application/json")
                    .header("Idempotency-Key", requestId)
                    .method("POST", HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            String envelope = response.body();
            if (envelope.contains("\"ok\":false")) {
                throw new InfraiException(errorCode(envelope), envelope, response.statusCode());
            }
            if (response.statusCode() == 429) {
                long delay = retryAfter(response, attempt);
                Thread.sleep(delay);
                continue;
            }
            if (response.statusCode() >= 500) {
                throw new IOException("Infrai transport status " + response.statusCode());
            }
            return envelope;
        }
        throw new IOException("retry budget exhausted");
    }

    private static long retryAfter(HttpResponse<String> response, int attempt) {
        return response.headers().firstValue("Retry-After")
                .map(value -> parseSeconds(value, attempt)).orElse(250L * (1L << attempt));
    }

    private static long parseSeconds(String value, int attempt) {
        try { return Math.max(100L, Long.parseLong(value) * 1000L); }
        catch (NumberFormatException ignored) { return 250L * (1L << attempt); }
    }

    private static String errorCode(String envelope) {
        int start = envelope.indexOf("\"code\":\"");
        if (start < 0) return "INFRAI_REQUEST_REJECTED";
        int from = start + 8;
        int end = envelope.indexOf('"', from);
        return end < 0 ? "INFRAI_REQUEST_REJECTED" : envelope.substring(from, end);
    }

    public static final class InfraiException extends IOException {
        public final String code;
        public final int status;
        public InfraiException(String code, String envelope, int status) {
            super(code + " (HTTP " + status + "): " + envelope);
            this.code = code;
            this.status = status;
        }
    }
}
