package software.ulpgc.matches.architecture.application.model;

import java.time.Instant;
import java.util.Objects;

public record Match(String id, String gameId, MatchPlayers players, Instant createdAt) {
    public Match {
        requireIdentifier(id);
        requireIdentifier(gameId);
        Objects.requireNonNull(players);
        Objects.requireNonNull(createdAt);
    }

    public Match(String id, String gameId, MatchPlayers players) {
        this(id, gameId, players, Instant.now());
    }

    private static void requireIdentifier(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("A match needs match and game identifiers");
    }
}
