package software.ulpgc.chess.architecture.application.ports;

import software.ulpgc.chess.architecture.application.model.State;

public interface StateDeserializer {
    State deserialize(String value);
}
