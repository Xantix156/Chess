package software.ulpgc.players.infrastructure.adapters;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import software.ulpgc.players.architecture.application.model.*;
import software.ulpgc.players.architecture.application.usecases.*;
import software.ulpgc.players.infrastructure.adapters.persistence.*;
import software.ulpgc.players.support.AuthenticationHttpClient;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;
import static software.ulpgc.players.support.AuthenticationHttpClient.json;

class RatingHttpTest {
    @TempDir Path directory;

    @Test
    void appliesOneResultAcrossBothRoutesAndRejectsClientErrors() throws Exception {
        var database = SqliteDatabase.open(directory.resolve("players.db"));
        var players = new SqlitePlayerRepository(database);
        players.save(new Player("w", new PlayerName("Blancas")));
        players.save(new Player("b", new PlayerName("Negras")));
        var routes = new RatingHttpRoutes(new AwardRatingUseCase(new SqliteRatingRepository(database)));
        try (var server = new PlayerHttpServer(new CreatePlayerUseCase(players, new UuidPlayerIdGenerator()),
                new GetPlayerUseCase(players), new UpdatePlayerUseCase(players), new FindPlayerByNameUseCase(players), null, routes).start("127.0.0.1", 0);
             var client = new AuthenticationHttpClient(server.port())) {
            String body = "{\"matchId\":\"match-1\",\"winnerId\":\"w\",\"loserId\":\"b\",\"points\":999}";
            assertEquals(50, json(client.post("/rating-results", body)).get("points").getAsInt());
            assertEquals(200, client.post("/api/rating-results", body).statusCode());
            assertEquals(1050, players.findById("w").orElseThrow().elo());
            assertEquals(950, players.findById("b").orElseThrow().elo());
            assertEquals(400, client.post("/rating-results", "{\"winnerId\":42}").statusCode());
            assertEquals(400, client.post("/rating-results", "{}").statusCode());
            assertEquals(404, client.post("/rating-results", body.replace("match-1", "match-2").replace("\"b\"", "\"absent\"")).statusCode());
            assertEquals(409, client.post("/rating-results", body.replace("\"w\"", "\"other\"")).statusCode());
            assertEquals(415, client.send("POST", "/rating-results", body, "text/plain").statusCode());
        }
    }
}
