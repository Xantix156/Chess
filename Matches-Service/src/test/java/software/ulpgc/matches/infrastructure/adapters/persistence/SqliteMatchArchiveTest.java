package software.ulpgc.matches.infrastructure.adapters.persistence;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import software.ulpgc.matches.architecture.application.model.*;
import software.ulpgc.matches.architecture.application.usecases.*;
import software.ulpgc.matches.infrastructure.adapters.ServiceUnavailableException;
import java.nio.file.Path;
import java.time.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class SqliteMatchArchiveTest {
    @TempDir Path directory;
    private SqliteMatchRepository matches;
    private SqliteMatchArchive archive;

    @BeforeEach void start() { var path = directory.resolve("matches.db"); matches = SqliteMatchRepository.open(path); archive = SqliteMatchArchive.open(path); }

    private Match match(String id, String timestamp) {
        var match = new Match(id, "g-" + id, new MatchPlayers("w", "b"), Instant.parse(timestamp)); matches.save(match); return match;
    }

    private ArchivedMatch entry(Match match, String white, String black) {
        return new ArchivedMatch(match, new MatchParticipants(new PlayerProfile("w", white, 1000), new PlayerProfile("b", black, 1100)), MatchOutcome.WHITE_WON);
    }

    @Test void filtersByEitherNameDateOrBothWithLiteralWildcardsAndUtcDayBoundaries() {
        archive.save(entry(match("one", "2027-01-02T00:00:00.001Z"), "José_100%", "María"));
        archive.save(entry(match("two", "2027-01-03T00:00:00Z"), "José", "Pedro"));
        assertEquals(2, archive.search(new ArchiveFilter("JOSE", null, 1)).total());
        assertEquals(1, archive.search(new ArchiveFilter("MARIA", null, 1)).total());
        assertEquals(0, archive.search(new ArchiveFilter("_%", null, 1)).total());
        assertEquals(1, archive.search(new ArchiveFilter("_100%", null, 1)).total());
        var day = archive.search(new ArchiveFilter("josé", LocalDate.parse("2027-01-02"), 1));
        assertEquals(1, day.total()); assertEquals("one", day.matches().getFirst().match().id());
        assertEquals(0, archive.search(new ArchiveFilter("Pedro", LocalDate.parse("2027-01-02"), 1)).total());
    }

    @Test void persistsSnapshotsWithoutDuplicatesAndPaginatesNewestFirst() {
        for (int i = 0; i < 23; i++) archive.save(entry(match("m" + i, Instant.parse("2027-01-02T10:00:00Z").plusSeconds(i).toString()), "Ana", "Luis"));
        var first = archive.search(new ArchiveFilter("", null, 1));
        var second = archive.search(new ArchiveFilter("", null, 2));
        assertEquals(23, first.total()); assertEquals(10, first.matches().size());
        assertEquals("m22", first.matches().getFirst().match().id());
        assertTrue(second.matches().stream().noneMatch(first.matches()::contains));
        assertEquals(3, archive.search(new ArchiveFilter("", null, 3)).matches().size());
        archive.save(entry(first.matches().getFirst().match(), "Changed", "Changed"));
        var reopened = SqliteMatchArchive.open(directory.resolve("matches.db"));
        assertEquals("Ana", reopened.search(new ArchiveFilter("Ana", null, 1)).matches().getFirst().participants().white().name());
        assertEquals(23, reopened.search(new ArchiveFilter("", null, 1)).total());
    }

    @Test void recoversOldFinishedMatchesSkipsOngoingGamesAndKeepsCachedResultsWhenOneSourceFails() {
        match("finished", "2027-01-02T10:00:00Z"); match("ongoing", "2027-01-02T11:00:00Z"); match("unavailable", "2027-01-02T12:00:00Z");
        var profiles = new AtomicInteger();
        var record = new ArchiveMatchUseCase(archive, id -> { profiles.incrementAndGet(); return new PlayerProfile(id, id.equals("w") ? "Ana" : "Luis", 1000); });
        var refresh = new RefreshMatchArchiveUseCase(archive, id -> {
            if (id.endsWith("unavailable")) throw new ServiceUnavailableException();
            return id.endsWith("finished") ? MatchOutcome.DRAW : MatchOutcome.ONGOING;
        }, record);
        var useCase = new SearchMatchArchiveUseCase(archive, refresh);
        var result = useCase.execute(new SearchMatchArchiveUseCase.Input("Ana", "2027-01-02", 1));
        assertTrue(result.page().incomplete()); assertEquals(1, result.page().total()); assertEquals(2, profiles.get());
        useCase.execute(new SearchMatchArchiveUseCase.Input("", null, 1));
        assertEquals(2, profiles.get());
        assertNotNull(useCase.execute(new SearchMatchArchiveUseCase.Input("", "2027-02-30", 1)).error());
        assertNotNull(useCase.execute(new SearchMatchArchiveUseCase.Input("", null, 0)).error());
    }

    @Test void completingAMatchArchivesItWithoutRequiringAnotherSearch() {
        match("finished", "2027-01-02T10:00:00Z");
        var record = new ArchiveMatchUseCase(archive, id -> new PlayerProfile(id, "Player " + id, 1000));
        var complete = new CompleteMatchUseCase(matches, id -> MatchOutcome.DRAW, (id, w, b) -> { fail("Draws do not rate players"); return null; }, record);
        assertTrue(complete.execute("finished").completion().finished());
        complete.execute("finished");
        assertEquals(1, archive.search(new ArchiveFilter("", null, 1)).total());
    }
}
