package software.ulpgc.chess.infrastructure.adapters.persistence;

import com.google.gson.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.architecture.application.usecases.*;
import software.ulpgc.chess.infrastructure.adapters.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class GameAgreementHttpTest {
    @TempDir Path directory;

    @Test void offersAndAgreedResultsSurviveARealServerRestartAndBlockFurtherMoves() throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            String id;
            try (var server = server()) {
                id = json(send(client, server, "/games", "{\"fen\":\"rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1\"}")).get("id").getAsString();
                assertEquals(200, action(client, server, id, "White", "OFFER_DRAW").statusCode());
            }
            try (var server = server()) {
                assertEquals("White", json(send(client, server, "/games/" + id, null)).get("drawOffer").getAsString());
                assertEquals(409, action(client, server, id, "White", "ACCEPT_DRAW").statusCode());
                var accepted = action(client, server, id, "Black", "ACCEPT_DRAW");
                assertEquals("DRAW_AGREED", json(accepted).getAsJsonObject("outcome").get("status").getAsString());
                assertEquals(400, send(client, server, "/games/" + id + "/actions", "{\"actor\":42}").statusCode());
            }
            try (var server = server()) {
                var game = json(send(client, server, "/games/" + id, null));
                assertEquals("DRAW_AGREED", game.getAsJsonObject("outcome").get("status").getAsString());
                assertEquals(409, send(client, server, "/api/games/" + id + "/moves", "{\"from\":\"e2\",\"to\":\"e4\"}").statusCode());
                assertTrue(Files.readString(directory.resolve(id.substring(0, 2)).resolve(id + ".pgn")).stripTrailing().endsWith("1/2-1/2"));
            }
        }
    }

    private GameHttpServer server() {
        var positions = new FenPositionDeserializer(new FenBoardDeserializer(), new FenStateDeserializer());
        var games = GamePersistence.open(directory, positions);
        var rules = new MoveRules();
        return new GameHttpServer(new CreateGameUseCase(games, positions, new UuidGameIdGenerator()), new GetGameUseCase(games),
                new MakeMoveUseCase(games, rules), new GetLegalMovesUseCase(games, rules), new EvaluateGameUseCase(rules),
                new CheckMoveUseCase(games, rules), new ApplyGameActionUseCase(games, rules)).start("127.0.0.1", 0);
    }

    private HttpResponse<String> action(HttpClient client, GameHttpServer server, String id, String actor, String action) throws Exception {
        return send(client, server, "/api/games/" + id + "/actions", "{\"actor\":\"" + actor + "\",\"action\":\"" + action + "\"}");
    }

    private HttpResponse<String> send(HttpClient client, GameHttpServer server, String path, String body) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.port() + path)).header("Content-Type", "application/json")
                .method(body == null ? "GET" : "POST", body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonObject json(HttpResponse<String> response) { return JsonParser.parseString(response.body()).getAsJsonObject(); }
}
