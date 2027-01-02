package software.ulpgc.matches.infrastructure.adapters.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import software.ulpgc.matches.architecture.application.domain.SearchConflictException;
import software.ulpgc.matches.architecture.application.model.*;
import java.nio.file.Path;
import java.time.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class SqliteMatchmakingQueueTest {
    @TempDir Path directory;
    private final Instant now = Instant.parse("2027-01-02T00:00:00Z");

    @Test
    void repeatedSearchesReuseOneTicketAndBothPlayersReceiveTheSameMatch() {
        var path = directory.resolve("matches.db");
        var queue = SqliteMatchmakingQueue.open(path);
        var created = new AtomicInteger();
        java.util.function.Function<MatchPlayers, Match> create = players -> {
            created.incrementAndGet(); return new Match("match-1", "game-1", players);
        };
        var first = queue.search("search-a", "white", now, now.plusSeconds(30), create);
        assertFalse(first.matched());
        assertEquals(first, queue.search("another-search", "white", now, now.plusSeconds(30), create));
        assertEquals(0, created.get());
        var second = queue.search("search-b", "black", now, now.plusSeconds(30), create);
        assertEquals(new MatchPlayers("white", "black"), second.match().players());
        var reopened = SqliteMatchmakingQueue.open(path);
        assertEquals(second.match(), reopened.search("search-a", "white", now, now.plusSeconds(30), create).match());
        assertEquals(second.match(), queue.search("search-b", "black", now, now.plusSeconds(30), create).match());
        assertEquals(1, created.get());
        assertThrows(SearchConflictException.class, () -> queue.search("search-a", "other", now, now.plusSeconds(30), create));
    }

    @Test
    void cancelledAndExpiredPlayersCannotBecomeOpponents() {
        var queue = SqliteMatchmakingQueue.open(directory.resolve("matches.db"));
        java.util.function.Function<MatchPlayers, Match> unused = players -> fail("Must not create a game");
        queue.search("first", "white", now, now.plusSeconds(30), unused);
        assertTrue(queue.cancel("first").isEmpty());
        assertTrue(queue.cancel("first").isEmpty());
        assertFalse(queue.search("second", "black", now, now.plusSeconds(30), unused).matched());
        assertFalse(queue.search("third", "other", now.plusSeconds(31), now.plusSeconds(61), unused).matched());
    }

    @Test
    void gameCreationFailureRollsBackTheJoinAndLeavesTheOpponentAvailable() {
        var queue = SqliteMatchmakingQueue.open(directory.resolve("matches.db"));
        queue.search("first", "white", now, now.plusSeconds(30), players -> fail("Still waiting"));
        assertThrows(IllegalStateException.class, () -> queue.search("second", "black", now, now.plusSeconds(30),
                players -> { throw new IllegalStateException("Game Service unavailable"); }));
        var matched = queue.search("retry", "other", now, now.plusSeconds(30), players -> new Match("match-1", "game-1", players));
        assertEquals(new MatchPlayers("white", "other"), matched.match().players());
    }

    @Test
    void cancellationDuringPairingReturnsTheAssignedMatchInsteadOfReportingCancellation() throws Exception {
        var queue = SqliteMatchmakingQueue.open(directory.resolve("matches.db"));
        queue.search("first", "white", now, now.plusSeconds(30), players -> fail("Still waiting"));
        var creating = new CountDownLatch(1);
        var finish = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var pair = executor.submit(() -> queue.search("second", "black", now, now.plusSeconds(30), players -> {
                creating.countDown();
                try { assertTrue(finish.await(3, TimeUnit.SECONDS)); }
                catch (InterruptedException exception) { throw new IllegalStateException(exception); }
                return new Match("match-1", "game-1", players);
            }));
            assertTrue(creating.await(3, TimeUnit.SECONDS));
            var cancel = executor.submit(() -> queue.cancel("first"));
            finish.countDown();
            assertEquals(pair.get().match(), cancel.get().orElseThrow());
        }
    }
}
