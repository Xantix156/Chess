package software.ulpgc.players.architecture.application.model;

import java.time.Instant;
import java.util.Objects;

public record Player(String id, PlayerName name, Instant createdAt, int elo) {
    public static final int INITIAL_ELO = 1000;
    public Player {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("A player needs an identifier");
        Objects.requireNonNull(name);
        Objects.requireNonNull(createdAt);
        if (elo < 0) throw new IllegalArgumentException("Elo cannot be negative");
    }

    public Player(String id, PlayerName name) {
        this(id, name, Instant.now(), INITIAL_ELO);
    }

    public Player(String id, PlayerName name, Instant createdAt) {
        this(id, name, createdAt, INITIAL_ELO);
    }

    public Player withName(PlayerName name) {
        return new Player(id, name, createdAt, elo);
    }

    public Player withElo(int elo) {
        return new Player(id, name, createdAt, elo);
    }
}
