package software.ulpgc.players.architecture.application.model;

import java.time.Instant;
import java.util.Objects;

public record Player(String id, PlayerName name, Instant createdAt) {
    public Player {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("A player needs an identifier");
        Objects.requireNonNull(name);
        Objects.requireNonNull(createdAt);
    }

    public Player(String id, PlayerName name) {
        this(id, name, Instant.now());
    }

    public Player withName(PlayerName name) {
        return new Player(id, name, createdAt);
    }
}
