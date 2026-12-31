package software.ulpgc.players.architecture.application.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class PlayerTest {
    @Test
    void normalizesNamesAndPreservesUnicodeCharacters() {
        assertEquals("José ♟", new PlayerName("  José ♟  ").value());
        assertEquals(50, new PlayerName("♟".repeat(50)).value().codePointCount(0, 50));
        assertEquals("😀".repeat(50), new PlayerName("😀".repeat(50)).value());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\u2003", "Ana\nMaría", "Ana\tMaría", "Ana\u0000", "\rAna"})
    void rejectsBlankNamesAndControlCharacters(String value) {
        assertThrows(IllegalArgumentException.class, () -> new PlayerName(value));
    }

    @Test
    void limitsNamesByUnicodeCharactersInsteadOfUtf16Units() {
        assertThrows(IllegalArgumentException.class, () -> new PlayerName("a".repeat(51)));
        assertThrows(IllegalArgumentException.class, () -> new PlayerName("😀".repeat(51)));
    }

    @Test
    void renamingPreservesIdentityDateAndThePreviousProfile() {
        Instant date = Instant.parse("2026-10-27T23:59:59.123456789Z");
        Player original = new Player("player-1", new PlayerName("Ana"), date);
        Player renamed = original.withName(new PlayerName("María"));
        assertEquals(original.id(), renamed.id());
        assertEquals(date, renamed.createdAt());
        assertEquals("María", renamed.name().value());
        assertEquals("Ana", original.name().value());
    }

    @Test
    void startsAt1000AllowsZeroAndRejectsNegativeElo() {
        Player player = new Player("player-1", new PlayerName("Ana"));
        assertEquals(1000, player.elo());
        assertEquals(0, player.withElo(0).elo());
        assertEquals(1250, player.withElo(1250).withName(new PlayerName("María")).elo());
        assertThrows(IllegalArgumentException.class, () -> player.withElo(-1));
        assertThrows(IllegalArgumentException.class,
                () -> new Player(player.id(), player.name(), player.createdAt(), -1));
        assertEquals(1000, player.elo());
    }
}
