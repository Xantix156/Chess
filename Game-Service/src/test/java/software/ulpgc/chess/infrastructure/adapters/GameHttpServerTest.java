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
import software.ulpgc.chess.architecture.application.usecases.MakeMoveUseCase;
import software.ulpgc.chess.architecture.application.usecases.GetLegalMovesUseCase;
import software.ulpgc.chess.architecture.application.usecases.EvaluateGameUseCase;
import software.ulpgc.chess.architecture.application.usecases.CheckMoveUseCase;
import software.ulpgc.chess.architecture.application.domain.MoveRules;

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
                new UpdateGameUseCase(repository, deserializer),
                new MakeMoveUseCase(repository, new MoveRules()),
                new GetLegalMovesUseCase(repository, new MoveRules()),
                new EvaluateGameUseCase(new MoveRules()),
                new CheckMoveUseCase(repository, new MoveRules())).start("127.0.0.1", 0);
        baseUrl = "http://127.0.0.1:" + server.port();
    }

    @AfterAll
    void stopServer() {
        if (server != null) server.close();
    }

    @Test
    void servesTheFrontendAndItsModulesFromTheSameServer() throws Exception {
        var page = get("/");
        assertEquals(200, page.statusCode());
        assertTrue(page.headers().firstValue("Content-Type").orElseThrow().startsWith("text/html"));
        assertTrue(page.body().contains("id=\"chessboard\""));
        assertTrue(page.body().contains("src=\"/src/main.js\""));
        assertEquals(page.body(), get("/?game=shared-id").body());

        var css = get("/styles.css");
        assertEquals(200, css.statusCode());
        assertTrue(css.headers().firstValue("Content-Type").orElseThrow().startsWith("text/css"));
        for (String module : new String[]{"main.js", "architecture/application/usecases/GameUseCases.js",
                "infrastructure/adapters/HttpGameService.js", "infrastructure/adapters/ui/BoardView.js",
                "infrastructure/adapters/ui/PromotionMenu.js", "infrastructure/adapters/ui/GameOutcomeView.js"}) {
            var response = get("/src/" + module);
            assertEquals(200, response.statusCode(), module);
            assertTrue(response.headers().firstValue("Content-Type").orElseThrow().contains("javascript"), module);
        }
        for (String path : new String[]{"/pom.xml", "/server.mjs", "/package.json", "/test/server.test.js"}) {
            assertEquals(404, get(path).statusCode(), path);
        }
    }

    @Test
    void frontendApiRoutesCreateMoveAndEditTheSameGamesAsTheOriginalApi() throws Exception {
        var created = api("/api/games", "POST", "{\"fen\":\"" + INITIAL_FEN + "\"}");
        assertEquals(201, created.statusCode());
        String id = json(created).get("id").getAsString();
        String path = "/api/games/" + id;
        assertEquals(path, created.headers().firstValue("Location").orElseThrow());
        assertEquals(json(get("/games/" + id)), json(get(path)));
        assertEquals(2, json(get(path + "/moves?from=e2")).getAsJsonArray("destinations").size());
        String move = "{\"from\":\"e2\",\"to\":\"e4\"}";
        assertTrue(json(api(path + "/moves/check", "POST", move)).get("legal").getAsBoolean());
        var moved = api(path + "/moves", "POST", move);
        assertEquals(200, moved.statusCode());
        assertEquals("Black", json(moved).getAsJsonObject("position").getAsJsonObject("state").get("turn").getAsString());
        assertEquals(200, api(path, "PUT", "{\"fen\":\"" + INITIAL_FEN + "\"}").statusCode());
        assertEquals(2, json(get(path + "/history")).getAsJsonArray("events").size());
        assertEquals(json(get("/games/" + id)), json(get(path)));
    }

    private HttpResponse<String> api(String path, String method, String body) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(5)).header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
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

    @Test
    void playsMovesAndCapturesUpdatingBoardAndState() throws Exception {
        String id = json(post("{\"fen\":\"" + INITIAL_FEN + "\"}", "application/json")).get("id").getAsString();
        var white = move(id, "{\"from\":\"e2\",\"to\":\"e4\"}", "application/json");
        assertEquals(200, white.statusCode());
        var whitePosition = json(white).getAsJsonObject("position");
        assertFalse(whitePosition.getAsJsonObject("board").has("e2"));
        assertEquals("WhitePawn", whitePosition.getAsJsonObject("board").get("e4").getAsString());
        assertEquals("Black", whitePosition.getAsJsonObject("state").get("turn").getAsString());
        assertEquals("e3", whitePosition.getAsJsonObject("state").get("enPassantSquare").getAsString());
        assertEquals(200, move(id, "{\"from\":\"d7\",\"to\":\"d5\"}", "application/json").statusCode());
        var captured = move(id, "{\"from\":\"e4\",\"to\":\"d5\"}", "application/json");
        assertEquals(200, captured.statusCode());
        assertEquals(id, json(captured).get("id").getAsString());
        var position = json(captured).getAsJsonObject("position");
        assertEquals(31, position.getAsJsonObject("board").size());
        assertEquals("WhitePawn", position.getAsJsonObject("board").get("d5").getAsString());
        assertEquals(2, position.getAsJsonObject("state").get("fullmoveNumber").getAsInt());
        assertEquals(0, position.getAsJsonObject("state").get("halfmoveClock").getAsInt());
        assertTrue(position.getAsJsonObject("state").get("enPassantSquare").isJsonNull());
        assertEquals(json(captured), json(get("/games/" + id)));
    }

    @Test
    void rejectedMovesAndBadRequestsPreserveThePosition() throws Exception {
        String id = json(post("{\"fen\":\"" + INITIAL_FEN + "\"}", "application/json")).get("id").getAsString();
        var before = json(get("/games/" + id));
        var wrongTurn = move(id, "{\"from\":\"e7\",\"to\":\"e5\"}", "application/json");
        assertEquals(409, wrongTurn.statusCode());
        assertEquals("WRONG_TURN", json(wrongTurn).get("error").getAsString());
        for (String body : new String[]{"{}", "null", "{", "[]", "{\"from\":\"e2x\",\"to\":\"e4\"}",
                "{\"from\":\"i2\",\"to\":\"e4\"}", "{\"from\":\"e2\",\"to\":\"e5\"}",
                "{\"from\":\"a1\",\"to\":\"a3\"}"}) {
            assertEquals(400, move(id, body, "application/json").statusCode(), body);
            assertEquals(before, json(get("/games/" + id)));
        }
        assertEquals(415, move(id, "text", "text/plain").statusCode());
        assertEquals(404, move("missing", "{\"from\":\"e2\",\"to\":\"e4\"}", "application/json").statusCode());
    }

    @Test
    void castlesOverHttpAndMovesBothPieces() throws Exception {
        String id = json(post("{\"fen\":\"4k3/8/8/8/8/8/8/4K2R w K - 0 1\"}", "application/json")).get("id").getAsString();
        var response = move(id, "{\"from\":\"e1\",\"to\":\"g1\"}", "application/json");
        assertEquals(200, response.statusCode());
        var board = json(response).getAsJsonObject("position").getAsJsonObject("board");
        assertEquals("WhiteKing", board.get("g1").getAsString());
        assertEquals("WhiteRook", board.get("f1").getAsString());
        assertFalse(board.has("e1"));
        assertFalse(board.has("h1"));
        assertEquals(json(response), json(get("/games/" + id)));
    }

    @Test
    void enPassantAndPromotionAreStoredAndInvalidChoicesAreRejected() throws Exception {
        String id = json(post("{\"fen\":\"4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 2\"}", "application/json")).get("id").getAsString();
        var captured = move(id, "{\"from\":\"e5\",\"to\":\"d6\"}", "application/json");
        assertEquals(200, captured.statusCode());
        var board = json(captured).getAsJsonObject("position").getAsJsonObject("board");
        assertEquals("WhitePawn", board.get("d6").getAsString());
        assertFalse(board.has("d5"));
        String promotionId = json(post("{\"fen\":\"4k3/1P6/8/8/8/8/8/4K3 w - - 0 1\"}", "application/json")).get("id").getAsString();
        var before = json(get("/games/" + promotionId));
        for (String invalid : new String[]{"King", "Pawn", "WhiteQueen", "unknown"}) {
            assertEquals(400, move(promotionId, "{\"from\":\"b7\",\"to\":\"b8\",\"promotion\":\"" + invalid + "\"}", "application/json").statusCode());
            assertEquals(before, json(get("/games/" + promotionId)));
        }
        var promoted = move(promotionId, "{\"from\":\"b7\",\"to\":\"b8\",\"promotion\":\"Knight\"}", "application/json");
        assertEquals(200, promoted.statusCode());
        assertEquals("WhiteKnight", json(promoted).getAsJsonObject("position").getAsJsonObject("board").get("b8").getAsString());
        assertEquals(json(promoted), json(get("/games/" + promotionId)));
    }

    @Test
    void legalDestinationsAreReadOnlyAndFollowTheCurrentTurn() throws Exception {
        String id = json(post("{\"fen\":\"" + INITIAL_FEN + "\"}", "application/json")).get("id").getAsString();
        var before = json(get("/games/" + id));
        var response = get("/games/" + id + "/moves?from=e2");
        assertEquals(200, response.statusCode());
        assertEquals("e2", json(response).get("from").getAsString());
        assertEquals(JsonParser.parseString("[\"e3\",\"e4\"]"), json(response).get("destinations"));
        assertEquals(JsonParser.parseString("[]"), json(get("/games/" + id + "/moves?from=c1")).get("destinations"));
        assertEquals(before, json(get("/games/" + id)));
        assertEquals(409, get("/games/" + id + "/moves?from=e7").statusCode());
        assertEquals(400, get("/games/" + id + "/moves?from=e3").statusCode());
        assertEquals(400, get("/games/" + id + "/moves?from=z9").statusCode());
        assertEquals(400, get("/games/" + id + "/moves").statusCode());
        assertEquals(404, get("/games/missing/moves?from=e2").statusCode());
        assertEquals(200, move(id, "{\"from\":\"e2\",\"to\":\"e4\"}", "application/json").statusCode());
        assertEquals(409, get("/games/" + id + "/moves?from=d2").statusCode());
        assertEquals(200, get("/games/" + id + "/moves?from=e7").statusCode());
    }

    @Test
    void foolsMateEndsTheGameAndFurtherMovesAreRejectedWithoutChanges() throws Exception {
        String id = json(post("{\"fen\":\"" + INITIAL_FEN + "\"}", "application/json")).get("id").getAsString();
        for (String[] squares : new String[][]{{"f2", "f3"}, {"e7", "e5"}, {"g2", "g4"}, {"d8", "h4"}}) {
            assertEquals(200, move(id, "{\"from\":\"" + squares[0] + "\",\"to\":\"" + squares[1] + "\"}", "application/json").statusCode());
        }
        var ended = json(get("/games/" + id));
        var outcome = ended.getAsJsonObject("outcome");
        assertEquals("CHECKMATE", outcome.get("status").getAsString());
        assertEquals("Black", outcome.get("winner").getAsString());
        assertEquals("e1", outcome.get("checkedKing").getAsString());
        var rejected = move(id, "{\"from\":\"e2\",\"to\":\"e4\"}", "application/json");
        assertEquals(409, rejected.statusCode());
        assertEquals("GAME_FINISHED", json(rejected).get("error").getAsString());
        assertEquals(ended, json(get("/games/" + id)));
        assertEquals(JsonParser.parseString("[]"), json(get("/games/" + id + "/moves?from=e1")).get("destinations"));
    }

    @Test
    void reportsCheckAndAllowsAnEscape() throws Exception {
        String id = json(post("{\"fen\":\"k3r3/8/8/8/8/8/8/4K3 w - - 0 1\"}", "application/json")).get("id").getAsString();
        var checked = json(get("/games/" + id)).getAsJsonObject("outcome");
        assertEquals("CHECK", checked.get("status").getAsString());
        assertEquals("e1", checked.get("checkedKing").getAsString());
        assertTrue(checked.get("winner").isJsonNull());
        var escaped = move(id, "{\"from\":\"e1\",\"to\":\"f1\"}", "application/json");
        assertEquals(200, escaped.statusCode());
        var outcome = json(escaped).getAsJsonObject("outcome");
        assertEquals("IN_PROGRESS", outcome.get("status").getAsString());
        assertTrue(outcome.get("checkedKing").isJsonNull());
    }

    @Test
    void loadedStalemateIsADrawAndReplacingFenReevaluatesTheGame() throws Exception {
        String id = json(post("{\"fen\":\"7k/5Q2/5K2/8/8/8/8/8 b - - 0 1\"}", "application/json")).get("id").getAsString();
        var outcome = json(get("/games/" + id)).getAsJsonObject("outcome");
        assertEquals("STALEMATE", outcome.get("status").getAsString());
        assertTrue(outcome.get("winner").isJsonNull());
        assertTrue(outcome.get("checkedKing").isJsonNull());
        assertEquals(409, move(id, "{\"from\":\"h8\",\"to\":\"g8\"}", "application/json").statusCode());
        var reset = put(id, "{\"fen\":\"" + INITIAL_FEN + "\"}", "application/json");
        assertEquals(200, reset.statusCode());
        assertEquals("IN_PROGRESS", json(reset).getAsJsonObject("outcome").get("status").getAsString());
        assertEquals(200, move(id, "{\"from\":\"e2\",\"to\":\"e4\"}", "application/json").statusCode());
    }

    @Test
    void historyRecordsMovesAndPositionEditsWithoutLosingEarlierPositions() throws Exception {
        String id = json(post("{\"fen\":\"" + INITIAL_FEN + "\"}", "application/json")).get("id").getAsString();
        var empty = json(get("/games/" + id + "/history"));
        assertEquals(INITIAL_FEN, empty.get("initialFen").getAsString());
        assertEquals(0, empty.getAsJsonArray("events").size());
        assertNotNull(java.time.Instant.parse(empty.get("createdAt").getAsString()));

        assertEquals(200, move(id, "{\"from\":\"e2\",\"to\":\"e4\"}", "application/json").statusCode());
        assertEquals(409, move(id, "{\"from\":\"d2\",\"to\":\"d4\"}", "application/json").statusCode());
        assertEquals(200, put(id, "{\"fen\":\"" + INITIAL_FEN + "\"}", "application/json").statusCode());
        var history = json(get("/games/" + id + "/history"));
        var events = history.getAsJsonArray("events");
        assertEquals(2, events.size());
        assertEquals("MOVE", events.get(0).getAsJsonObject().get("type").getAsString());
        assertEquals("e4", events.get(0).getAsJsonObject().getAsJsonObject("move").get("to").getAsString());
        assertEquals("POSITION_REPLACED", events.get(1).getAsJsonObject().get("type").getAsString());
        assertTrue(events.get(1).getAsJsonObject().get("move").isJsonNull());
        assertEquals(INITIAL_FEN, events.get(1).getAsJsonObject().get("fen").getAsString());
        assertEquals(200, put(id, "{\"fen\":\"" + INITIAL_FEN + "\"}", "application/json").statusCode());
        assertEquals(history, json(get("/games/" + id + "/history")));
        assertEquals(404, get("/games/missing/history").statusCode());
    }

    @Test
    void checkingMovesIsReadOnlyAndReportsLegalityAndInputErrors() throws Exception {
        String id = json(post("{\"fen\":\"" + INITIAL_FEN + "\"}", "application/json")).get("id").getAsString();
        var before = json(get("/games/" + id));
        var history = json(get("/games/" + id + "/history"));
        var legal = check(id, "{\"from\":\"e2\",\"to\":\"e4\"}", "application/json");
        assertEquals(200, legal.statusCode());
        assertTrue(json(legal).get("legal").getAsBoolean());
        assertTrue(json(legal).get("error").isJsonNull());
        var illegal = check(id, "{\"from\":\"e2\",\"to\":\"e5\"}", "application/json");
        assertEquals(200, illegal.statusCode());
        assertFalse(json(illegal).get("legal").getAsBoolean());
        assertEquals("INVALID_MOVE", json(illegal).get("error").getAsString());
        assertEquals("WRONG_TURN", json(check(id, "{\"from\":\"e7\",\"to\":\"e5\"}", "application/json")).get("error").getAsString());
        assertEquals(404, check("missing", "{\"from\":\"e2\",\"to\":\"e4\"}", "application/json").statusCode());
        assertEquals(400, check(id, "{", "application/json").statusCode());
        assertEquals(400, check(id, "{\"from\":\"z9\",\"to\":\"e4\"}", "application/json").statusCode());
        assertEquals(415, check(id, "{}", "text/plain").statusCode());
        assertEquals(before, json(get("/games/" + id)));
        assertEquals(history, json(get("/games/" + id + "/history")));
    }

    @Test
    void checkingAProposedMoveAlsoRespectsTheEndOfTheGame() throws Exception {
        String id = json(post("{\"fen\":\"7k/5Q2/5K2/8/8/8/8/8 b - - 0 1\"}", "application/json")).get("id").getAsString();
        var result = check(id, "{\"from\":\"h8\",\"to\":\"g8\"}", "application/json");
        assertEquals(200, result.statusCode());
        assertFalse(json(result).get("legal").getAsBoolean());
        assertEquals("GAME_FINISHED", json(result).get("error").getAsString());
        assertEquals(0, json(get("/games/" + id + "/history")).getAsJsonArray("events").size());
    }

    private HttpResponse<String> check(String id, String body, String contentType) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(baseUrl + "/games/" + id + "/moves/check"))
                .timeout(Duration.ofSeconds(5)).header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> move(String id, String body, String contentType) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(baseUrl + "/games/" + id + "/moves"))
                .timeout(Duration.ofSeconds(5)).header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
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
