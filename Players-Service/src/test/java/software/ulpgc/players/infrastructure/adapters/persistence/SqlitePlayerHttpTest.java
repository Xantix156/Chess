package software.ulpgc.players.infrastructure.adapters.persistence;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import software.ulpgc.players.architecture.application.usecases.*;
import software.ulpgc.players.infrastructure.adapters.PlayerHttpServer;
import software.ulpgc.players.infrastructure.adapters.UuidPlayerIdGenerator;
import java.net.URI;
import java.net.http.*;
import java.nio.file.Path;
import java.time.Duration;
import static org.junit.jupiter.api.Assertions.*;

class SqlitePlayerHttpTest {
    @TempDir Path directory;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @Test
    void createsQueriesAndRenamesThenRestoresProfilesAndEloAfterRestart() throws Exception {
        JsonObject saved;
        try (var server = server()) {
            var created = request(server, "POST", "/players", "{\"name\":\"Ana\"}");
            assertEquals(201, created.statusCode());
            assertEquals(1000, json(created).get("elo").getAsInt());
            assertEquals(json(created), json(request(server, "GET", "/players?name=Ana", null)));
            assertEquals(409, request(server, "POST", "/players", "{\"name\":\" Ana \"}").statusCode());
            String path = created.headers().firstValue("Location").orElseThrow();
            var renamed = request(server, "PUT", path, "{\"name\":\"Marta\"}");
            assertEquals(200, renamed.statusCode());
            saved = json(renamed);
            assertEquals(404, request(server, "GET", "/players?name=Ana", null).statusCode());
        }
        try (var restarted = server()) {
            assertEquals(saved, json(request(restarted, "GET", "/api/players?name=Marta", null)));
            assertEquals(saved, json(request(restarted, "GET", "/players/" + saved.get("id").getAsString(), null)));
            assertEquals(409, request(restarted, "POST", "/players", "{\"name\":\"Marta\"}").statusCode());
        }
    }

    private PlayerHttpServer server() {
        var repository = SqlitePlayerRepository.open(directory.resolve("players.db"));
        return new PlayerHttpServer(new CreatePlayerUseCase(repository, new UuidPlayerIdGenerator()),
                new GetPlayerUseCase(repository), new UpdatePlayerUseCase(repository),
                new FindPlayerByNameUseCase(repository)).start("127.0.0.1", 0);
    }

    private HttpResponse<String> request(PlayerHttpServer server, String method, String path, String body) throws Exception {
        var publisher = body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body);
        return client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.port() + path))
                .timeout(Duration.ofSeconds(5)).header("Content-Type", "application/json")
                .method(method, publisher).build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonObject json(HttpResponse<String> response) {
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }
}
