package software.ulpgc.chess.infrastructure.adapters.persistence;

import com.google.gson.Gson;
import software.ulpgc.chess.architecture.application.model.*;
import software.ulpgc.chess.architecture.application.ports.GameDeserializer;
import software.ulpgc.chess.architecture.application.ports.PositionDeserializer;

import java.time.Instant;

public class JsonGameDeserializer implements GameDeserializer {
    private final Gson gson;
    private final PositionDeserializer positions;

    public JsonGameDeserializer(Gson gson, PositionDeserializer positions) {
        this.gson = gson;
        this.positions = positions;
    }

    @Override
    public Game deserialize(String data) {
        StoredGame stored = gson.fromJson(data, StoredGame.class);
        if (stored == null || stored.version() != 1 || stored.history() == null) {
            throw new IllegalArgumentException("Unsupported or incomplete stored game");
        }
        return new Game(stored.id(), positions.deserialize(stored.initialFen()),
                stored.history().stream().map(this::event).toList(), Instant.parse(stored.createdAt()));
    }

    private GameEvent event(StoredGame.Event event) {
        if (event.type() == null) throw new IllegalArgumentException("Missing history event type");
        Move move = null;
        if (event.type() == GameEvent.Type.MOVE) {
            move = new Move(square(event.from()), square(event.to()),
                    event.promotion() == null ? null : Promotion.valueOf(event.promotion()));
        } else if (event.from() != null || event.to() != null || event.promotion() != null) {
            throw new IllegalArgumentException("A position replacement cannot contain a move");
        }
        return new GameEvent(event.type(), move, positions.deserialize(event.fen()), Instant.parse(event.occurredAt()));
    }

    private Square square(String value) {
        if (value == null || !value.matches("[a-h][1-8]")) throw new IllegalArgumentException("Invalid stored move");
        return Square.at(value);
    }
}
