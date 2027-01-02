package software.ulpgc.matches.infrastructure.adapters;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import software.ulpgc.matches.architecture.application.model.*;
import software.ulpgc.matches.architecture.application.usecases.*;
import software.ulpgc.matches.infrastructure.adapters.persistence.*;
import software.ulpgc.matches.support.MatchHttpClient;
import java.nio.file.Path;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;
import static software.ulpgc.matches.support.MatchHttpClient.*;

class MatchArchiveHttpTest {
    @TempDir Path directory;

    @Test void exposesFinishedMatchesWithCombinedFiltersInsteadOfTreatingFinishedAsAnIdentifier() throws Exception {
        var path = directory.resolve("matches.db"); var matches = SqliteMatchRepository.open(path); var archive = SqliteMatchArchive.open(path);
        matches.save(new Match("m", "g", new MatchPlayers("w", "b"), Instant.parse("2027-01-02T10:00:00Z")));
        var record = new ArchiveMatchUseCase(archive, id -> new PlayerProfile(id, id.equals("w") ? "José" : "Luis", 1000));
        var search = new SearchMatchArchiveUseCase(archive, new RefreshMatchArchiveUseCase(archive, id -> MatchOutcome.BLACK_WON, record));
        try (var server = new MatchHttpServer(new CreateMatchUseCase(matches, new UuidMatchIdGenerator()), new GetMatchUseCase(matches), null,
                new MatchArchiveHttpRoutes(search)).start("127.0.0.1", 0); var client = new MatchHttpClient(server.port())) {
            var response = client.send("GET", "/api/matches/finished?name=JOSE&date=2027-01-02", null);
            assertEquals(200, response.statusCode()); assertEquals(1, json(response).get("total").getAsInt());
            var entry = json(response).getAsJsonArray("matches").get(0).getAsJsonObject();
            assertEquals("José", entry.getAsJsonObject("white").get("name").getAsString());
            assertEquals("0-1", entry.get("result").getAsString());
            assertEquals(0, json(client.send("GET", "/matches/finished?date=2027-01-03", null)).get("total").getAsInt());
            assertError(client.send("GET", "/matches/finished?page=oops", null), 400, "INVALID_FILTER");
            assertError(client.send("GET", "/matches/finished?date=not-a-date", null), 400, "INVALID_FILTER");
            assertError(client.send("GET", "/matches/finished?page=0", null), 400, "INVALID_FILTER");
            assertEquals(200, client.send("GET", "/matches/m", null).statusCode());
        }
    }
}
