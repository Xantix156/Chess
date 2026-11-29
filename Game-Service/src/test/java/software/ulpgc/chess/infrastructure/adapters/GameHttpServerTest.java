package software.ulpgc.chess.infrastructure.adapters;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import software.ulpgc.chess.architecture.application.usecases.CreateGameUseCase;
import software.ulpgc.chess.architecture.application.usecases.GetGameUseCase;
import software.ulpgc.chess.architecture.application.usecases.UpdateGameUseCase;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GameHttpServerTest {
    private static final String INITIAL_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private GameHttpServer server;
    private String baseUrl;

    @BeforeAll
    void startServer() {
        var repository = new InMemoryGameRepository();
        var deserializer = new FenPositionDeserializer(new FenBoardDeserializer(), new FenStateDeserializer());
        var create = new CreateGameUseCase(repository, deserializer, new UuidGameIdGenerator());
        server = new GameHttpServer(create, new GetGameUseCase(repository),
                new UpdateGameUseCase(repository, deserializer)).start("127.0.0.1", 0);
        baseUrl = "http://127.0.0.1:" + server.port();
    }

    @AfterAll
    void stopServer() {
        if (server != null) server.close();
    }

    @Test
    void createsAndRetrievesACompleteGameOverHttp() throws Exception {
        var created = post("{\"fen\":\"" + INITIAL_FEN + "\"}", "application/json");
        assertEquals(201, created.statusCode());
        String id = json(created).get("id").getAsString();
        assertFalse(id.isBlank());
        assertEquals("/games/" + id, created.headers().firstValue("Location").orElseThrow());

        var retrieved = get("/games/" + id);
        assertEquals(200, retrieved.statusCode());
        assertTrue(retrieved.headers().firstValue("Content-Type").orElseThrow().startsWith("application/json"));
        assertEquals(id, json(retrieved).get("id").getAsString());
        JsonObject position = json(retrieved).getAsJsonObject("position");
        JsonObject board = position.getAsJsonObject("board");
        assertEquals(32, board.size());
        Map<String, String> backRank = Map.of("a", "Rook", "b", "Knight", "c", "Bishop",
                "d", "Queen", "e", "King", "f", "Bishop", "g", "Knight", "h", "Rook");
        backRank.forEach((file, piece) -> {
            assertEquals("White" + piece, board.get(file + "1").getAsString());
            assertEquals("WhitePawn", board.get(file + "2").getAsString());
            assertEquals("BlackPawn", board.get(file + "7").getAsString());
            assertEquals("Black" + piece, board.get(file + "8").getAsString());
        });
        JsonObject state = position.getAsJsonObject("state");
        assertEquals("White", state.get("turn").getAsString());
        assertTrue(state.get("whiteKingSideCastling").getAsBoolean());
        assertTrue(state.get("whiteQueenSideCastling").getAsBoolean());
        assertTrue(state.get("blackKingSideCastling").getAsBoolean());
        assertTrue(state.get("blackQueenSideCastling").getAsBoolean());
        assertTrue(state.get("enPassantSquare").isJsonNull());
        assertEquals(0, state.get("halfmoveClock").getAsInt());
        assertEquals(1, state.get("fullmoveNumber").getAsInt());
    }

    @Test
    void independentGamesKeepTheirOwnPositions() throws Exception {
        String first = json(post("{\"fen\":\"" + INITIAL_FEN + "\"}", "application/json")).get("id").getAsString();
        String fen = "7k/8/8/3p4/4P3/8/8/K7 b - e3 9 12";
        String second = json(post("{\"fen\":\"" + fen + "\"}", "application/json")).get("id").getAsString();
        assertNotEquals(first, second);
        JsonObject position = json(get("/games/" + second)).getAsJsonObject("position");
        assertEquals(4, position.getAsJsonObject("board").size());
        assertEquals("BlackPawn", position.getAsJsonObject("board").get("d5").getAsString());
        JsonObject state = position.getAsJsonObject("state");
        assertEquals("Black", state.get("turn").getAsString());
        assertFalse(state.get("whiteKingSideCastling").getAsBoolean());
        assertEquals("e3", state.get("enPassantSquare").getAsString());
        assertEquals(9, state.get("halfmoveClock").getAsInt());
        assertEquals(12, state.get("fullmoveNumber").getAsInt());
        assertEquals(32, json(get("/games/" + first)).getAsJsonObject("position").getAsJsonObject("board").size());
    }

    @Test
    void missingGameReturns404WithJson() throws Exception {
        var response = get("/games/does-not-exist");
        assertEquals(404, response.statusCode());
        assertEquals("GAME_NOT_FOUND", json(response).get("error").getAsString());
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        for (String body : new String[]{"{", "[]", "{\"fen\":{}}"}) {
            var response = post(body, "application/json");
            assertEquals(400, response.statusCode(), body);
            assertEquals("INVALID_REQUEST", json(response).get("error").getAsString());
        }
    }

    @Test
    void missingOrUnreadableFenReturns400() throws Exception {
        for (String body : new String[]{"{}", "null", "{\"fen\":\" \"}", "{\"fen\":\"invalid\"}"}) {
            var response = post(body, "application/json");
            assertEquals(400, response.statusCode(), body);
            assertEquals("INVALID_POSITION", json(response).get("error").getAsString());
        }
    }

    @Test
    void nonJsonContentReturns415() throws Exception {
        var response = post(INITIAL_FEN, "text/plain");
        assertEquals(415, response.statusCode());
        assertEquals("UNSUPPORTED_MEDIA_TYPE", json(response).get("error").getAsString());
    }

    @Test
    void updatesAndRetrievesTheSameGameWithoutChangingOtherGames() throws Exception {
        String id = json(post("{\"fen\":\"" + INITIAL_FEN + "\"}", "application/json")).get("id").getAsString();
        String otherId = json(post("{\"fen\":\"" + INITIAL_FEN + "\"}", "application/json")).get("id").getAsString();
        String body = "{\"fen\":\"7k/8/8/3p4/4P3/8/8/K7 b - - 0 12\"}";
        var updated = put(id, body, "application/json");
        assertEquals(200, updated.statusCode());
        assertEquals(id, json(updated).get("id").getAsString());
        assertEquals(json(updated), json(get("/games/" + id)));
        assertEquals(4, json(updated).getAsJsonObject("position").getAsJsonObject("board").size());
        assertEquals("Black", json(updated).getAsJsonObject("position").getAsJsonObject("state").get("turn").getAsString());
        assertEquals(json(updated), json(put(id, body, "application/json")));
        assertEquals(32, json(get("/games/" + otherId)).getAsJsonObject("position").getAsJsonObject("board").size());
    }

    @Test
    void failedUpdatePreservesThePreviousPosition() throws Exception {
        String id = json(post("{\"fen\":\"" + INITIAL_FEN + "\"}", "application/json")).get("id").getAsString();
        for (String body : new String[]{"{}", "{\"fen\":\"invalid\"}", "{"}) {
            assertEquals(400, put(id, body, "application/json").statusCode());
        }
        assertEquals(415, put(id, "text", "text/plain").statusCode());
        assertEquals(404, put("missing", "{\"fen\":\"" + INITIAL_FEN + "\"}", "application/json").statusCode());
        assertEquals(32, json(get("/games/" + id)).getAsJsonObject("position").getAsJsonObject("board").size());
    }

    private HttpResponse<String> put(String id, String body, String contentType) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(baseUrl + "/games/" + id))
                .timeout(Duration.ofSeconds(5)).header("Content-Type", contentType)
                .PUT(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String body, String contentType) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(baseUrl + "/games"))
                .timeout(Duration.ofSeconds(5)).header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String path) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(5)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonObject json(HttpResponse<String> response) {
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }
}
