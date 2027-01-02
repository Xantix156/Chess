package software.ulpgc.matches.infrastructure.adapters;

import com.google.gson.Gson;
import io.javalin.Javalin;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import software.ulpgc.matches.architecture.application.usecases.*;
import software.ulpgc.matches.infrastructure.adapters.persistence.*;
import software.ulpgc.matches.support.MatchHttpClient;
import java.net.URI;
import java.nio.file.Path;
import java.time.Clock;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.*;
import static org.junit.jupiter.api.Assertions.*;
import static software.ulpgc.matches.support.MatchHttpClient.*;

class MatchmakingHttpTest {
    @TempDir Path directory;
    private final AtomicInteger games = new AtomicInteger();
    private final AtomicBoolean gameAvailable = new AtomicBoolean(true);
    private Javalin provider;
    private ServiceHttpClient remote;
    private MatchHttpServer server;
    private MatchHttpClient client;

    @BeforeEach
    void start() {
        provider = Javalin.create(config -> {
            config.routes.get("/players/{id}", context -> {
                String id = context.pathParam("id");
                context.contentType("application/json");
                if (!Set.of("white", "black", "other").contains(id)) context.status(404).result("{}");
                else context.result(new Gson().toJson(Map.of("id", id)));
            });
            config.routes.post("/games", context -> {
                if (!gameAvailable.get()) { context.status(503); return; }
                assertTrue(context.body().contains("KQkq"));
                context.status(201).contentType("application/json").result("{\"id\":\"game-" + games.incrementAndGet() + "\"}");
            });
        }).start("127.0.0.1", 0);
        remote = new ServiceHttpClient();
        server = server().start("127.0.0.1", 0);
        client = new MatchHttpClient(server.port());
    }

    @AfterEach
    void stop() { client.close(); server.close(); remote.close(); provider.stop(); }

    @Test
    void twoPlayersReceiveOneSharedGameAndSearchesSurviveRestart() throws Exception {
        var waiting = client.send("POST", "/api/matchmaking/search", body("search-a", "white"));
        assertEquals(202, waiting.statusCode());
        assertEquals("WAITING", json(waiting).get("status").getAsString());
        var paired = client.send("POST", "/matchmaking/search", body("search-b", "black"));
        assertEquals(200, paired.statusCode());
        var match = json(paired).getAsJsonObject("match");
        assertEquals("game-1", match.get("gameId").getAsString());
        assertEquals("white", match.getAsJsonObject("players").get("whitePlayerId").getAsString());
        assertEquals(match, json(client.send("POST", "/matchmaking/search", body("search-a", "white"))).getAsJsonObject("match"));
        server.close(); server = server().start("127.0.0.1", 0);
        try (var reopened = new MatchHttpClient(server.port())) {
            assertEquals(match, json(reopened.send("POST", "/api/matchmaking/search", body("search-b", "black"))).getAsJsonObject("match"));
            assertEquals(match, json(reopened.send("GET", "/matches/" + match.get("id").getAsString(), null)));
        }
        assertEquals(1, games.get());
    }

    @Test
    void simultaneousRequestsNeverPairAPlayerWithThemselvesOrCreateDuplicateGames() throws Exception {
        client.send("POST", "/matchmaking/search", body("a", "white"));
        var repeated = client.send("POST", "/matchmaking/search", body("another-a", "white"));
        assertEquals("a", json(repeated).get("requestId").getAsString());
        assertEquals(0, games.get());
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = executor.submit(() -> client.send("POST", "/matchmaking/search", body("b", "black")));
            var second = executor.submit(() -> client.send("POST", "/matchmaking/search", body("c", "other")));
            assertEquals(List.of(200, 202), java.util.stream.Stream.of(first.get().statusCode(), second.get().statusCode()).sorted().toList());
        }
        assertEquals(1, games.get());
    }

    @Test
    void cancellationIsIdempotentAndDoesNotDiscardAnAlreadyCreatedMatch() throws Exception {
        client.send("POST", "/matchmaking/search", body("a", "white"));
        assertEquals(204, client.send("DELETE", "/matchmaking/a", null).statusCode());
        assertEquals(204, client.send("DELETE", "/api/matchmaking/a", null).statusCode());
        assertEquals(202, client.send("POST", "/matchmaking/search", body("b", "black")).statusCode());
        var paired = client.send("POST", "/matchmaking/search", body("c", "other"));
        var cancelled = client.send("DELETE", "/api/matchmaking/b", null);
        assertEquals(200, cancelled.statusCode());
        assertEquals(json(paired).getAsJsonObject("match"), json(cancelled));
    }

    @Test
    void unavailableGameServiceLeavesTheWaitingPlayerAvailableForRetry() throws Exception {
        client.send("POST", "/matchmaking/search", body("a", "white"));
        gameAvailable.set(false);
        assertError(client.send("POST", "/matchmaking/search", body("b", "black")), 502, "SERVICE_UNAVAILABLE");
        gameAvailable.set(true);
        assertEquals(200, client.send("POST", "/matchmaking/search", body("b", "black")).statusCode());
        assertEquals(1, games.get());
    }

    @Test
    void invalidRequestsAndUnknownPlayersAreRejected() throws Exception {
        assertError(client.send("POST", "/matchmaking/search", "{}"), 400, "INVALID_INPUT");
        assertError(client.send("POST", "/matchmaking/search", "{\"playerId\":42}"), 400, "INVALID_REQUEST");
        assertError(client.send("POST", "/matchmaking/search", body("a", "missing")), 404, "PLAYER_NOT_FOUND");
        client.send("POST", "/matchmaking/search", body("a", "white"));
        assertError(client.send("POST", "/matchmaking/search", body("a", "black")), 409, "SEARCH_CONFLICT");
        assertEquals(0, games.get());
    }

    private MatchHttpServer server() {
        var path = directory.resolve("matches.db");
        var repository = SqliteMatchRepository.open(path);
        var queue = SqliteMatchmakingQueue.open(path);
        var url = URI.create("http://127.0.0.1:" + provider.port());
        var find = new FindMatchUseCase(queue, new HttpPlayerDirectory(remote, url), new HttpGameCreator(remote, url), new UuidMatchIdGenerator(), Clock.systemUTC());
        return new MatchHttpServer(new CreateMatchUseCase(repository, new UuidMatchIdGenerator()), new GetMatchUseCase(repository),
                new MatchmakingHttpRoutes(find, new CancelMatchSearchUseCase(queue), List.of("http://127.0.0.1:7070")));
    }

    private String body(String requestId, String playerId) { return new Gson().toJson(Map.of("requestId", requestId, "playerId", playerId)); }
}
