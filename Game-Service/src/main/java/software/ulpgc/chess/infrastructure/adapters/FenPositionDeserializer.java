package software.ulpgc.chess.infrastructure.adapters;

import software.ulpgc.chess.architecture.application.model.Position;
import software.ulpgc.chess.architecture.application.ports.BoardDeserializer;
import software.ulpgc.chess.architecture.application.ports.PositionDeserializer;
import software.ulpgc.chess.architecture.application.ports.StateDeserializer;

public class FenPositionDeserializer implements PositionDeserializer {

    private final BoardDeserializer boardDeserializer;
    private final StateDeserializer stateDeserializer;

    public FenPositionDeserializer(BoardDeserializer boardDeserializer, StateDeserializer stateDeserializer) {
        this.boardDeserializer = boardDeserializer;
        this.stateDeserializer = stateDeserializer;
    }

    @Override
    public Position deserialize(String value) {
        return new Position(boardDeserializer.deserialize(value), stateDeserializer.deserialize(value));
    }
}
