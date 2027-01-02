package software.ulpgc.matches.infrastructure.adapters;

import com.google.gson.*;
import io.javalin.Javalin;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import software.ulpgc.matches.architecture.application.model.*;
import software.ulpgc.matches.architecture.application.usecases.*;
import software.ulpgc.matches.infrastructure.adapters.persistence.*;
import software.ulpgc.matches.support.MatchHttpClient;
import java.net.URI;
import java.nio.file.Path;
import java.time.Clock;
import java.util.*;
import java.util.concurrent.atomic.*;
import static org.junit.jupiter.api.Assertions.*;
import static software.ulpgc.matches.support.MatchHttpClient.*;

class MatchProgressHttpTest {
    @TempDir Path directory;
    private Javalin provider;
    private MatchHttpServer server;
    private MatchHttpClient client;
    private ServiceHttpClient remote;
    private final AtomicReference<String> outcome = new AtomicReference<>("IN_PROGRESS");
    private final AtomicInteger awards = new AtomicInteger();
    private final AtomicBoolean available = new AtomicBoolean(true);
    private final AtomicReference<String> actor = new AtomicReference<>();

    @BeforeEach void start() {
        provider = Javalin.create(config -> {
            config.routes.get("/players/{id}", context -> {
                if (!available.get()) { context.status(503); return; }
                String id = context.pathParam("id");
                context.contentType("application/json").result(new Gson().toJson(Map.of("id", id, "name", id.equals("w") ? "Ana" : "Luis", "elo", id.equals("w") ? 900 : 1100)));
            });
            config.routes.get("/games/{id}", context -> {
                if (!available.get()) { context.status(503); return; }
                context.contentType("application/json").result(new Gson().toJson(Map.of("id", context.pathParam("id"),
                        "outcome", Map.of("status", outcome.get(), "winner", "Black"))));
            });
            config.routes.post("/rating-results", context -> {
                var input = JsonParser.parseString(context.body()).getAsJsonObject();
                assertFalse(input.has("points"));
                assertEquals("b", input.get("winnerId").getAsString());
                assertEquals("w", input.get("loserId").getAsString());
                awards.incrementAndGet(); input.addProperty("points", 50);
                context.contentType("application/json").result(input.toString());
            });
            config.routes.post("/games/{id}/actions", context -> {
                var input = JsonParser.parseString(context.body()).getAsJsonObject();
                actor.set(input.get("actor").getAsString());
                String action = input.get("action").getAsString();
                if (action.equals("RESIGN")) outcome.set("RESIGNED");
                if (action.equals("ACCEPT_DRAW")) outcome.set("DRAW_AGREED");
                context.contentType("application/json").result("{\"id\":\"g\"}");
            });
        }).start("127.0.0.1", 0);
        remote = new ServiceHttpClient();
        var url = URI.create("http://127.0.0.1:" + provider.port());
        var path = directory.resolve("matches.db");
        var matches = SqliteMatchRepository.open(path);
        matches.save(new Match("m", "g", new MatchPlayers("w", "b")));
        var queue = SqliteMatchmakingQueue.open(path);
        var find = new FindMatchUseCase(queue, id -> true, () -> "new-game", new UuidMatchIdGenerator(), Clock.systemUTC());
        var complete = new CompleteMatchUseCase(matches, new HttpGameOutcomeReader(remote, url), new HttpRatingGateway(remote, url));
        var progress = new MatchProgressHttpRoutes(new GetMatchParticipantsUseCase(matches, new HttpPlayerProfiles(remote, url)), complete,
                new ApplyMatchActionUseCase(matches, new HttpGameActionGateway(remote, url), complete));
        var routes = new MatchmakingHttpRoutes(find, new CancelMatchSearchUseCase(queue), List.of("http://127.0.0.1:7070"), progress);
        server = new MatchHttpServer(new CreateMatchUseCase(matches, new UuidMatchIdGenerator()), new GetMatchUseCase(matches), routes).start("127.0.0.1", 0);
        client = new MatchHttpClient(server.port());
    }

    @AfterEach void stop() { client.close(); server.close(); remote.close(); provider.stop(); }

    @Test void exposesNamesAndRatingsAndReadsTheWinnerFromGameInsteadOfTheRequest() throws Exception {
        var players = json(client.send("GET", "/api/matches/m/players", null));
        assertEquals("Ana", players.getAsJsonObject("white").get("name").getAsString());
        assertEquals(1100, players.getAsJsonObject("black").get("elo").getAsInt());
        assertFalse(json(client.send("POST", "/matches/m/result", "{\"winner\":\"White\"}")).get("finished").getAsBoolean());
        assertEquals(0, awards.get());
        outcome.set("CHECKMATE");
        var result = json(client.send("POST", "/api/matches/m/result", "{\"winner\":\"White\"}"));
        assertTrue(result.get("finished").getAsBoolean());
        assertEquals("b", result.getAsJsonObject("rating").get("winnerId").getAsString());
        assertEquals(50, result.getAsJsonObject("rating").get("points").getAsInt());
        assertEquals(1, awards.get());
    }

    @Test void drawsDoNotAwardPointsAndRemoteFailuresCanBeRetried() throws Exception {
        outcome.set("STALEMATE");
        assertTrue(json(client.send("POST", "/matches/m/result", null)).get("finished").getAsBoolean());
        assertEquals(0, awards.get());
        available.set(false);
        assertError(client.send("POST", "/matches/m/result", null), 502, "SERVICE_UNAVAILABLE");
        assertError(client.send("GET", "/matches/m/players", null), 502, "SERVICE_UNAVAILABLE");
        assertError(client.send("POST", "/matches/absent/result", null), 404, "MATCH_NOT_FOUND");
        available.set(true);
        assertEquals(200, client.send("GET", "/matches/m/players", null).statusCode());
    }

    @Test void onlyParticipantsCanActAndTheColorComesFromTheMatch() throws Exception {
        assertError(client.send("POST", "/matches/m/actions", "{\"playerId\":\"outsider\",\"action\":\"RESIGN\"}"), 403, "NOT_PARTICIPANT");
        assertNull(actor.get());
        assertEquals(200, client.send("POST", "/api/matches/m/actions", "{\"playerId\":\"b\",\"action\":\"OFFER_DRAW\"}").statusCode());
        assertEquals("Black", actor.get());
        assertEquals(0, awards.get());
        assertEquals(200, client.send("POST", "/matches/m/actions", "{\"playerId\":\"w\",\"actor\":\"Black\",\"action\":\"RESIGN\"}").statusCode());
        assertEquals("White", actor.get());
        assertEquals(1, awards.get());
        assertError(client.send("POST", "/matches/m/actions", "{\"playerId\":42}"), 400, "INVALID_INPUT");
    }

    @Test void acceptingADrawCompletesTheGameWithoutRatingIt() throws Exception {
        assertEquals(200, client.send("POST", "/matches/m/actions", "{\"playerId\":\"b\",\"action\":\"ACCEPT_DRAW\"}").statusCode());
        assertEquals("DRAW_AGREED", outcome.get());
        assertEquals(0, awards.get());
        assertTrue(json(client.send("POST", "/matches/m/result", null)).get("finished").getAsBoolean());
    }
}
