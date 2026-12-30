package software.ulpgc.chess.architecture.application.domain;

import software.ulpgc.chess.architecture.application.model.GameError;
import software.ulpgc.chess.architecture.application.model.Move;
import software.ulpgc.chess.architecture.application.model.Observer;
import software.ulpgc.chess.architecture.application.model.Position;

public class MoveValidator implements Observer {
    private final MoveRules rules;

    public MoveValidator(MoveRules rules) {
        this.rules = rules;
    }

    @Override
    public void check(Position position, Move move) {
        if (rules.evaluate(position).finished()) throw new InvalidMoveException(GameError.GAME_FINISHED);
        if (move == null) throw new InvalidMoveException(GameError.INVALID_MOVE);
    }
}
