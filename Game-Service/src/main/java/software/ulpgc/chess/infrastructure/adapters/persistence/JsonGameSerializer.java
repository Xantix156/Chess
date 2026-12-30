package software.ulpgc.chess.infrastructure.adapters.persistence;

import com.google.gson.Gson;
import software.ulpgc.chess.architecture.application.model.Game;
import software.ulpgc.chess.architecture.application.model.GameEvent;
import software.ulpgc.chess.architecture.application.model.Move;
import software.ulpgc.chess.architecture.application.model.Square;
import software.ulpgc.chess.architecture.application.ports.GameSerializer;
import software.ulpgc.chess.infrastructure.adapters.FenPositionSerializer;

public class JsonGameSerializer implements GameSerializer {
    private final Gson gson;
    private final FenPositionSerializer positions = new FenPositionSerializer();

    public JsonGameSerializer(Gson gson) {
        this.gson = gson;
    }

    @Override
    public String serialize(Game game) {
        return gson.toJson(new StoredGame(1, game.id(), game.createdAt().toString(),
                positions.serialize(game.initialPosition()), game.history().stream().map(this::event).toList()));
    }

    private StoredGame.Event event(GameEvent event) {
        Move move = event.move();
        return new StoredGame.Event(event.type(), move == null ? null : coordinate(move.from()),
                move == null ? null : coordinate(move.to()),
                move == null || move.promotion() == null ? null : move.promotion().name(),
                positions.serialize(event.position()), event.occurredAt().toString());
    }

    private String coordinate(Square square) {
        return "" + square.file().getSymbol() + square.rank().getValue();
    }
}
