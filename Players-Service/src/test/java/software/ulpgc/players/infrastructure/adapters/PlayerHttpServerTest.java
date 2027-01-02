package software.ulpgc.players.infrastructure.adapters;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.*;
import software.ulpgc.players.architecture.application.usecases.*;
import software.ulpgc.players.support.PlayerRepositoryStub;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class PlayerHttpServerTest {
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private PlayerHttpServer server;
    private String baseUrl;

    @BeforeEach
    void start() {
        var repository = new PlayerRepositoryStub();
        server = new PlayerHttpServer(new CreatePlayerUseCase(repository, new UuidPlayerIdGenerator()),
                new GetPlayerUseCase(repository), new UpdatePlayerUseCase(repository),
                new FindPlayerByNameUseCase(repository)).start("127.0.0.1", 0);
        baseUrl = "http://127.0.0.1:" + server.port();
    }

    @AfterEach
    void stop() {
        if (server != null) server.close();
    }

    @Test
    void bothRoutePrefixesCreateRetrieveAndRenameProfiles() throws Exception {
        for (String prefix : new String[]{"", "/api"}) {
            String name = prefix.isEmpty() ? "José ♟" : "José API ♟";
            String renamedName = prefix.isEmpty() ? "María" : "María API";
            var created = request("POST", prefix + "/players", "{\"name\":\"  " + name + "  \"}");
            assertEquals(201, created.statusCode());
            assertTrue(created.headers().firstValue("Content-Type").orElseThrow().startsWith("application/json"));
            var player = json(created);
            assertEquals(Set.of("id", "name", "createdAt", "elo"), player.keySet());
            assertEquals(name, player.get("name").getAsString());
            assertEquals(1000, player.get("elo").getAsInt());
            assertNotNull(UUID.fromString(player.get("id").getAsString()));
            assertNotNull(Instant.parse(player.get("createdAt").getAsString()));
            String path = prefix + "/players/" + player.get("id").getAsString();
            assertEquals(path, created.headers().firstValue("Location").orElseThrow());
            assertEquals(player, json(request("GET", path, null)));
            var renamed = request("PUT", path, "{\"name\":\"" + renamedName + "\"}");
            assertEquals(200, renamed.statusCode());
            assertEquals(player.get("id"), json(renamed).get("id"));
            assertEquals(player.get("createdAt"), json(renamed).get("createdAt"));
            assertEquals(renamedName, json(renamed).get("name").getAsString());
            assertEquals(json(renamed), json(request("GET", path, null)));
        }
    }

    @Test
    void differentPlayersAreIndependentAndRepeatedRenamesAreIdempotent() throws Exception {
        var first = request("POST", "/players", "{\"name\":\"Ana\"}");
        var second = request("POST", "/api/players", "{\"name\":\"Berta\"}");
        assertNotEquals(json(first).get("id"), json(second).get("id"));
        String path = first.headers().firstValue("Location").orElseThrow();
        var renamed = request("PUT", path, "{\"name\":\"Marta\"}");
        assertEquals(json(renamed), json(request("PUT", path, "{\"name\":\"Marta\"}")));
        assertEquals(json(second), json(request("GET", second.headers().firstValue("Location").orElseThrow(), null)));
        assertEquals(json(renamed), json(request("GET", "/api" + path, null)));
    }

    @Test
    void missingPlayersReturn404AndCannotBeCreatedWithPut() throws Exception {
        for (String prefix : new String[]{"", "/api"}) {
            String path = prefix + "/players/missing";
            assertError(request("GET", path, null), 404, "PLAYER_NOT_FOUND");
            assertError(request("PUT", path, "{\"name\":\"Ana\"}"), 404, "PLAYER_NOT_FOUND");
            assertError(request("GET", path, null), 404, "PLAYER_NOT_FOUND");
        }
    }

    @Test
    void invalidNamesNeverChangeAnExistingProfile() throws Exception {
        var original = request("POST", "/players", "{\"name\":\"Ana\"}");
        String path = original.headers().firstValue("Location").orElseThrow();
        for (String body : new String[]{"{}", "{\"name\":null}", "{\"name\":\" \"}",
                "{\"name\":\"Ana\\n\"}", "{\"name\":\"" + "a".repeat(51) + "\"}"}) {
            assertError(request("POST", "/players", body), 400, "INVALID_NAME");
            assertError(request("PUT", path, body), 400, "INVALID_NAME");
        }
        assertEquals(json(original), json(request("GET", path, null)));
    }

    @Test
    void malformedJsonAndIncorrectFieldTypesAreRejected() throws Exception {
        var original = request("POST", "/players", "{\"name\":\"Ana\"}");
        String path = original.headers().firstValue("Location").orElseThrow();
        for (String body : new String[]{"{", "null", "[]", "true", "\"Ana\"", "{'name':'Ana'}", "{\"name\":{}}",
                "{\"name\":42}", "{\"name\":true}", "{\"name\":\"Ana\"} trailing"}) {
            assertError(request("POST", "/players", body), 400, "INVALID_REQUEST");
            assertError(request("PUT", path, body), 400, "INVALID_REQUEST");
        }
        assertEquals(json(original), json(request("GET", path, null)));
    }

    @Test
    void requestsNeedJsonContentType() throws Exception {
        var original = request("POST", "/players", "{\"name\":\"Ana\"}");
        String path = original.headers().firstValue("Location").orElseThrow();
        assertError(send(baseUrl, "POST", "/players", "Ana", "text/plain"), 415, "UNSUPPORTED_MEDIA_TYPE");
        assertError(send(baseUrl, "PUT", path, "Ana", "text/plain"), 415, "UNSUPPORTED_MEDIA_TYPE");
        assertEquals(json(original), json(request("GET", path, null)));
    }

    @Test
    void identifierFailuresBecomeJsonErrorsWithoutExposingExceptionDetails() throws Exception {
        var repository = new PlayerRepositoryStub();
        var create = new CreatePlayerUseCase(repository, () -> { throw new IllegalStateException("private storage path"); });
        try (var broken = new PlayerHttpServer(create, new GetPlayerUseCase(repository), new UpdatePlayerUseCase(repository),
                new FindPlayerByNameUseCase(repository)).start("127.0.0.1", 0)) {
            var response = send("http://127.0.0.1:" + broken.port(), "POST", "/players", "{\"name\":\"Ana\"}", "application/json");
            assertError(response, 500, "INTERNAL_ERROR");
            assertFalse(response.body().contains("private storage path"));
        }
    }

    @Test
    void looksUpNamesAndReturnsConflictsWithoutChangingProfiles() throws Exception {
        var original = request("POST", "/players", "{\"name\":\"José + ♟\",\"elo\":9000}");
        assertEquals(1000, json(original).get("elo").getAsInt());
        String encoded = java.net.URLEncoder.encode(" José + ♟ ", java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(json(original), json(request("GET", "/api/players?name=" + encoded, null)));
        assertError(request("POST", "/players", "{\"name\":\" José + ♟ \"}"), 409, "NAME_ALREADY_EXISTS");
        var other = request("POST", "/players", "{\"name\":\"Berta\"}");
        String path = other.headers().firstValue("Location").orElseThrow();
        assertError(request("PUT", path, "{\"name\":\"José + ♟\"}"), 409, "NAME_ALREADY_EXISTS");
        assertEquals(json(other), json(request("GET", path, null)));
        assertError(request("GET", "/players?name=missing", null), 404, "PLAYER_NOT_FOUND");
        assertError(request("GET", "/players", null), 400, "INVALID_NAME");
        assertError(request("GET", "/players?name=%20", null), 400, "INVALID_NAME");
    }

    private HttpResponse<String> request(String method, String path, String body) throws Exception {
        return send(baseUrl, method, path, body, "application/json; charset=utf-8");
    }

    private HttpResponse<String> send(String base, String method, String path, String body, String type) throws Exception {
        var publisher = body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body);
        return client.send(HttpRequest.newBuilder(URI.create(base + path)).timeout(Duration.ofSeconds(5))
                .header("Content-Type", type).method(method, publisher).build(), HttpResponse.BodyHandlers.ofString());
    }

    private void assertError(HttpResponse<String> response, int status, String error) {
        assertEquals(status, response.statusCode(), response.body());
        assertEquals(error, json(response).get("error").getAsString(), response.body());
    }

    private JsonObject json(HttpResponse<String> response) {
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }
}
