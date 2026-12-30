package software.ulpgc.chess.architecture.application.ports;

import software.ulpgc.chess.architecture.application.model.Board;

public interface BoardDeserializer {
    Board deserialize(String value);
}
