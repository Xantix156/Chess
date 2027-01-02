package software.ulpgc.matches.support;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import static org.junit.jupiter.api.Assertions.*;

public final class MatchHttpClient implements AutoCloseable {
    private final HttpClient client = HttpClient.newHttpClient();
    private final String baseUrl;

    public MatchHttpClient(int port) { baseUrl = "http://127.0.0.1:" + port; }

    public HttpResponse<String> send(String method, String path, String body) throws Exception {
        return send(method, path, body, "application/json; charset=utf-8");
    }

    public HttpResponse<String> send(String method, String path, String body, String type) throws Exception {
        var publisher = body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body);
        var request = HttpRequest.newBuilder(URI.create(baseUrl + path)).timeout(Duration.ofSeconds(5))
                .header("Content-Type", type).method(method, publisher).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    public static JsonObject json(HttpResponse<String> response) { return JsonParser.parseString(response.body()).getAsJsonObject(); }

    public static void assertError(HttpResponse<String> response, int status, String code) {
        assertEquals(status, response.statusCode(), response.body());
        assertEquals(code, json(response).get("error").getAsString());
        assertEquals("no-store", response.headers().firstValue("Cache-Control").orElseThrow());
    }

    @Override public void close() { client.close(); }
}
