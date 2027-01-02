package software.ulpgc.matches.infrastructure.adapters;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;

public final class ServiceHttpClient implements AutoCloseable {
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();

    HttpResponse<String> get(URI uri) { return send(request(uri).GET().build()); }

    HttpResponse<String> post(URI uri, String body) {
        return send(request(uri).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build());
    }

    private HttpRequest.Builder request(URI uri) {
        return HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(3)).header("Accept", "application/json");
    }

    private HttpResponse<String> send(HttpRequest request) {
        try { return client.send(request, HttpResponse.BodyHandlers.ofString()); }
        catch (IOException exception) { throw new ServiceUnavailableException(exception); }
        catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new ServiceUnavailableException(exception);
        }
    }

    @Override public void close() { client.close(); }
}
