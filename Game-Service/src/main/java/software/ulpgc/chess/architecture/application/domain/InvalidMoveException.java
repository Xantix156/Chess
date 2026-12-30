package software.ulpgc.chess.architecture.application.domain;

import software.ulpgc.chess.architecture.application.model.GameError;

public class InvalidMoveException extends RuntimeException {
    private final GameError error;

    public InvalidMoveException(GameError error) {
        super(error.name());
        this.error = error;
    }

    public GameError error() { return error; }
}
