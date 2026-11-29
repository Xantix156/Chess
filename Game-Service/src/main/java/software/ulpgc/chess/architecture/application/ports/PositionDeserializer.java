package software.ulpgc.chess.architecture.application.ports;

import software.ulpgc.chess.architecture.application.model.Position;

public interface PositionDeserializer {
    Position deserialize(String value);
}
