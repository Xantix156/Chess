package software.ulpgc.matches.infrastructure.adapters;

import com.google.gson.Gson;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import software.ulpgc.matches.architecture.application.usecases.*;
import software.ulpgc.matches.infrastructure.adapters.persistence.SqliteMatchRepository;
import software.ulpgc.matches.support.MatchHttpClient;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.Executors;
import static org.junit.jupiter.api.Assertions.*;
import static software.ulpgc.matches.support.MatchHttpClient.*;

class MatchHttpServerTest {
    @TempDir Path directory;
    private Path database;
    private MatchHttpServer server;
    private MatchHttpClient client;

    @BeforeEach
    void start() {
        database = directory.resolve("matches.db");
        server = server().start("127.0.0.1", 0);
        client = new MatchHttpClient(server.port());
    }

    @AfterEach
    void stop() { client.close(); server.close(); }

    @Test
    void bothPrefixesCreateAndRetrieveTheCompleteEncounter() throws Exception {
        for (String prefix : new String[]{"", "/api"}) {
            var created = client.send("POST", prefix + "/matches", body("game-" + prefix));
            assertEquals(201, created.statusCode(), created.body());
            var match = json(created);
            assertEquals(Set.of("id", "gameId", "players", "createdAt"), match.keySet());
            assertNotNull(UUID.fromString(match.get("id").getAsString()));
            assertNotNull(java.time.Instant.parse(match.get("createdAt").getAsString()));
            assertEquals("Jugador ' ♟", match.getAsJsonObject("players").get("whitePlayerId").getAsString());
            assertEquals("player-black", match.getAsJsonObject("players").get("blackPlayerId").getAsString());
            String location = created.headers().firstValue("Location").orElseThrow();
            assertEquals(prefix + "/matches/" + match.get("id").getAsString(), location);
            var retrieved = client.send("GET", location, null);
            assertEquals(200, retrieved.statusCode());
            assertEquals(match, json(retrieved));
        }
    }

    @Test
    void encountersRemainAvailableAfterTheHttpServerRestarts() throws Exception {
        var created = client.send("POST", "/api/matches", body("game-1"));
        server.close();
        server = server().start("127.0.0.1", 0);
        try (var reopened = new MatchHttpClient(server.port())) {
            var response = reopened.send("GET", created.headers().firstValue("Location").orElseThrow(), null);
            assertEquals(200, response.statusCode());
            assertEquals(json(created), json(response));
        }
    }

    @Test
    void concurrentRequestsForOneGameHaveOnlyOneWinner() throws Exception {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = executor.submit(() -> client.send("POST", "/matches", body("same-game")));
            var second = executor.submit(() -> client.send("POST", "/api/matches", body("same-game")));
            var responses = List.of(first.get(), second.get());
            assertEquals(List.of(201, 409), responses.stream().map(response -> response.statusCode()).sorted().toList());
            var winner = responses.stream().filter(response -> response.statusCode() == 201).findFirst().orElseThrow();
            var conflict = responses.stream().filter(response -> response.statusCode() == 409).findFirst().orElseThrow();
            assertError(conflict, 409, "GAME_ALREADY_MATCHED");
            assertEquals(json(winner), json(client.send("GET", winner.headers().firstValue("Location").orElseThrow(), null)));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{", "null", "[]", "true", "\"text\"", "{} trailing", "{'gameId':'game-1'}",
            "{\"gameId\":42}", "{\"gameId\":\"game-1\",\"whitePlayerId\":true}",
            "{\"gameId\":\"game-1\",\"blackPlayerId\":[]}"})
    void malformedJsonAndNonTextIdentifiersAreRejected(String body) throws Exception {
        assertError(client.send("POST", "/api/matches", body), 400, "INVALID_REQUEST");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"gameId\":null}", "{\"gameId\":\"game-1\"}",
            "{\"gameId\":\" \" ,\"whitePlayerId\":\"white\",\"blackPlayerId\":\"black\"}",
            "{\"gameId\":\"game-1\",\"whitePlayerId\":\"same\",\"blackPlayerId\":\"same\"}"})
    void invalidEncounterDataIsReportedByTheUseCase(String body) throws Exception {
        assertError(client.send("POST", "/matches", body), 400, "INVALID_INPUT");
    }

    @Test
    void reportsMissingMatchesUnsupportedRequestsAndOversizedBodies() throws Exception {
        assertError(client.send("GET", "/matches/missing", null), 404, "MATCH_NOT_FOUND");
        assertError(client.send("POST", "/matches", body("game-1"), "text/plain"), 415, "UNSUPPORTED_MEDIA_TYPE");
        assertError(client.send("POST", "/matches", "x".repeat(9000)), 413, "REQUEST_TOO_LARGE");
        assertError(client.send("GET", "/matches", null), 405, "METHOD_NOT_ALLOWED");
        assertError(client.send("PUT", "/api/matches/missing", "{}"), 405, "METHOD_NOT_ALLOWED");
        assertError(client.send("GET", "/unknown", null), 404, "NOT_FOUND");
    }

    @Test
    void internalFailuresAreNotConvertedIntoInvalidInput() throws Exception {
        var repository = SqliteMatchRepository.open(database);
        var create = new CreateMatchUseCase(repository, () -> { throw new IllegalStateException("private generator details"); });
        try (var broken = new MatchHttpServer(create, new GetMatchUseCase(repository)).start("127.0.0.1", 0);
             var other = new MatchHttpClient(broken.port())) {
            var response = other.send("POST", "/matches", body("game-1"));
            assertEquals(500, response.statusCode());
            assertFalse(response.body().contains("private generator details"));
        }
    }

    private MatchHttpServer server() {
        var repository = SqliteMatchRepository.open(database);
        return new MatchHttpServer(new CreateMatchUseCase(repository, new UuidMatchIdGenerator()), new GetMatchUseCase(repository));
    }

    private String body(String gameId) {
        return new Gson().toJson(Map.of("gameId", gameId, "whitePlayerId", "Jugador ' ♟", "blackPlayerId", "player-black"));
    }
}
