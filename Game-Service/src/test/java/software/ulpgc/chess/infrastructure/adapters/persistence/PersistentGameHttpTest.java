package software.ulpgc.chess.infrastructure.adapters.persistence;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.Strictness;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.architecture.application.usecases.*;
import software.ulpgc.chess.infrastructure.adapters.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class PersistentGameHttpTest {
    @TempDir Path directory;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @Test
    void stoppingAndReconstructingTheServerKeepsTheBoardHistoryAndOutcome() throws Exception {
        String id;
        JsonObject before;
        JsonObject history;
        try (GameHttpServer server = server()) {
            String base = "http://127.0.0.1:" + server.port();
            var created = send(base + "/games", "POST",
                    "{\"fen\":\"rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1\"}");
            assertEquals(201, created.statusCode());
            id = json(created).get("id").getAsString();
            for (String[] move : new String[][]{{"f2", "f3"}, {"e7", "e5"}, {"g2", "g4"}, {"d8", "h4"}}) {
                assertEquals(200, send(base + "/games/" + id + "/moves", "POST",
                        "{\"from\":\"" + move[0] + "\",\"to\":\"" + move[1] + "\"}").statusCode());
            }
            before = json(send(base + "/games/" + id, "GET", ""));
            history = json(send(base + "/games/" + id + "/history", "GET", ""));
            assertEquals("CHECKMATE", before.getAsJsonObject("outcome").get("status").getAsString());
            assertEquals(4, history.getAsJsonArray("events").size());
        }

        try (GameHttpServer restarted = server()) {
            String base = "http://127.0.0.1:" + restarted.port();
            assertEquals(before, json(send(base + "/games/" + id, "GET", "")));
            assertEquals(history, json(send(base + "/games/" + id + "/history", "GET", "")));
            assertEquals(409, send(base + "/games/" + id + "/moves", "POST",
                    "{\"from\":\"e2\",\"to\":\"e4\"}").statusCode());
            assertEquals(history, json(send(base + "/games/" + id + "/history", "GET", "")));
        }
    }

    private GameHttpServer server() {
        var positions = new FenPositionDeserializer(new FenBoardDeserializer(), new FenStateDeserializer());
        var gson = new GsonBuilder().serializeNulls().setStrictness(Strictness.STRICT).create();
        var repository = new StoredGameRepository(new FileGameStore(directory), new JsonGameSerializer(gson),
                new JsonGameDeserializer(gson, positions));
        var rules = new MoveRules();
        return new GameHttpServer(new CreateGameUseCase(repository, positions, new UuidGameIdGenerator()),
                new GetGameUseCase(repository), new UpdateGameUseCase(repository, positions),
                new MakeMoveUseCase(repository, rules), new GetLegalMovesUseCase(repository, rules),
                new EvaluateGameUseCase(rules), new CheckMoveUseCase(repository, rules)).start("127.0.0.1", 0);
    }

    private HttpResponse<String> send(String url, String method, String body) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .method(method, body.isEmpty() ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body))
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonObject json(HttpResponse<String> response) {
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }
}
