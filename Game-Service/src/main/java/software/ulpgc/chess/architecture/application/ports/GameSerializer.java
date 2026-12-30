package software.ulpgc.chess.architecture.application.ports;

import software.ulpgc.chess.architecture.application.model.Game;

public interface GameSerializer {
    String serialize(Game game);
}
