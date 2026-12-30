package software.ulpgc.chess.architecture.application.ports;

import java.util.Optional;
import java.util.function.UnaryOperator;

public interface GameStore {
    Optional<String> load(String id);
    void save(String id, String game);
    Optional<String> update(String id, UnaryOperator<String> change);
}
