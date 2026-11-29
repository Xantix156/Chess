package software.ulpgc.chess.architecture.application.ports;

import software.ulpgc.chess.architecture.application.model.Game;

import java.util.Optional;

public interface GameRepository {
    void save(Game game);
    Optional<Game> findById(String id);
}
