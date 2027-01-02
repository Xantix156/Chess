package software.ulpgc.matches.architecture.application.model;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class MatchTest {
    @Test
    void participantsHaveDistinctIdsAndExplicitColors() {
        var players = new MatchPlayers("white-player", "black-player");
        assertEquals("white-player", players.whitePlayerId());
        assertEquals("black-player", players.blackPlayerId());
        assertThrows(IllegalArgumentException.class, () -> new MatchPlayers("same-player", "same-player"));
    }

    @Test
    void missingParticipantAndGameIdentifiersCannotFormAMatch() {
        for (String id : new String[]{null, "", "  "}) {
            assertThrows(IllegalArgumentException.class, () -> new MatchPlayers(id, "black-player"));
            assertThrows(IllegalArgumentException.class, () -> new MatchPlayers("white-player", id));
            var players = new MatchPlayers("white-player", "black-player");
            assertThrows(IllegalArgumentException.class, () -> new Match("match-1", id, players));
            assertThrows(IllegalArgumentException.class, () -> new Match(id, "game-1", players));
        }
    }

    @Test
    void aStoredMatchPreservesItsGameParticipantsAndCreationDate() {
        var players = new MatchPlayers("player-1", "player-2");
        var date = Instant.parse("2027-01-02T00:00:00Z");
        var match = new Match("match-1", "game-1", players, date);
        assertEquals("game-1", match.gameId());
        assertEquals(players, match.players());
        assertEquals(date, match.createdAt());
        assertThrows(NullPointerException.class, () -> new Match("match-1", "game-1", null, date));
        assertThrows(NullPointerException.class, () -> new Match("match-1", "game-1", players, null));
    }
}
