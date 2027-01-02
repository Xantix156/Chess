package software.ulpgc.players.infrastructure.adapters.persistence;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import software.ulpgc.players.architecture.application.model.*;
import software.ulpgc.players.architecture.application.usecases.AwardRatingUseCase;
import java.nio.file.Path;
import java.util.concurrent.Executors;
import static org.junit.jupiter.api.Assertions.*;

class SqliteRatingTest {
    @TempDir Path directory;
    private SqliteDatabase database;
    private SqlitePlayerRepository players;
    private AwardRatingUseCase award;
    private final AwardRatingUseCase.Input input = new AwardRatingUseCase.Input("match-1", "winner", "loser");

    private void start(int winner, int loser) {
        database = SqliteDatabase.open(directory.resolve("players.db"));
        players = new SqlitePlayerRepository(database);
        players.save(new Player("winner", new PlayerName("Ganador")).withElo(winner));
        players.save(new Player("loser", new PlayerName("Perdedor")).withElo(loser));
        award = new AwardRatingUseCase(new SqliteRatingRepository(database));
    }

    @ParameterizedTest
    @CsvSource({"900,1100,100,1000,1000", "1100,900,50,1150,850", "1000,1000,50,1050,950", "1000,20,50,1050,0"})
    void awardsPointsAccordingToTheOpponentAndNeverMakesEloNegative(int winner, int loser, int points, int nextWinner, int nextLoser) {
        start(winner, loser);
        assertEquals(points, award.execute(input).award().points());
        assertElo(nextWinner, nextLoser);
    }

    @Test
    void concurrentRequestsAndRestartAwardExactlyOnce() throws Exception {
        start(900, 1100);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var requests = java.util.stream.IntStream.range(0, 12).mapToObj(index -> executor.submit(() -> award.execute(input))).toList();
            for (var request : requests) assertEquals(100, request.get().award().points());
        }
        var reopened = new AwardRatingUseCase(new SqliteRatingRepository(SqliteDatabase.open(directory.resolve("players.db"))));
        assertEquals(100, reopened.execute(input).award().points());
        assertElo(1000, 1000);
    }

    @Test
    void rejectsChangingAWinnerOrUnknownParticipantsWithoutUpdatingProfiles() {
        start(1000, 1000);
        assertEquals(RatingResult.Error.INVALID_INPUT, award.execute(new AwardRatingUseCase.Input("m", "winner", "winner")).error());
        assertEquals(RatingResult.Error.PLAYER_NOT_FOUND, award.execute(new AwardRatingUseCase.Input("m", "winner", "absent")).error());
        assertElo(1000, 1000);
        award.execute(input);
        assertEquals(RatingResult.Error.RESULT_CONFLICT, award.execute(new AwardRatingUseCase.Input("match-1", "loser", "winner")).error());
        assertElo(1050, 950);
    }

    @Test
    void failureToRecordTheAwardRollsBackBothProfiles() {
        start(1000, 1000);
        database.execute(connection -> {
            try (var statement = connection.createStatement()) {
                statement.execute("CREATE TRIGGER reject_award BEFORE INSERT ON rating_awards BEGIN SELECT RAISE(ABORT, 'Failure'); END");
            }
            return null;
        });
        assertThrows(IllegalStateException.class, () -> award.execute(input));
        assertElo(1000, 1000);
    }

    private void assertElo(int winner, int loser) {
        assertEquals(winner, players.findById("winner").orElseThrow().elo());
        assertEquals(loser, players.findById("loser").orElseThrow().elo());
    }
}
