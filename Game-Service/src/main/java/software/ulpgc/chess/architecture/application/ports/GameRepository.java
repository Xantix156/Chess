package software.ulpgc.chess.architecture.application.ports;

import software.ulpgc.chess.architecture.application.model.Game;

import java.util.Optional;
import java.util.function.UnaryOperator;

public interface GameRepository {
    void save(Game game);
    Optional<Game> findById(String id);
    /** Aplica el cambio de forma atomica; si falla, conserva la partida anterior. */
    Optional<Game> update(String id, UnaryOperator<Game> change);
}
