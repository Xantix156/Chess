package software.ulpgc.chess.architecture.application.model;

import java.time.Instant;
import java.util.Objects;

public record GameEvent(Type type, Move move, Position position, Instant occurredAt) {
    public enum Type { MOVE, POSITION_REPLACED }

    public GameEvent {
        Objects.requireNonNull(type);
        Objects.requireNonNull(position);
        Objects.requireNonNull(occurredAt);
        if ((type == Type.MOVE) != (move != null)) {
            throw new IllegalArgumentException("Only move events contain a move");
        }
    }
}
