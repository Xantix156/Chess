package software.ulpgc.chess.architecture.application.domain;

import software.ulpgc.chess.architecture.application.model.*;
import java.util.List;
import java.util.function.BiFunction;
import static software.ulpgc.chess.architecture.application.domain.Squares.opposite;

final class GameOutcomeEvaluator {
    private final KingSafety safety;

    GameOutcomeEvaluator(KingSafety safety) { this.safety = safety; }

    GameOutcome evaluate(Position position, BiFunction<Position, Square, List<Square>> destinations) {
        if (!safety.playable(position.board())) return new GameOutcome(GameStatus.UNPLAYABLE, null, null);
        Color turn = position.state().turn();
        Square king = safety.kingSquare(position.board(), turn);
        boolean check = safety.isAttacked(position.board(), king, opposite(turn));
        return outcome(check, hasLegalMove(position, destinations), king, turn);
    }

    private boolean hasLegalMove(Position position, BiFunction<Position, Square, List<Square>> destinations) {
        return Squares.all().stream().filter(from -> belongsToTurn(position, from))
                .anyMatch(from -> !destinations.apply(position, from).isEmpty());
    }

    private boolean belongsToTurn(Position position, Square from) {
        Piece piece = position.board().pieceAt(from);
        return piece != null && piece.color() == position.state().turn();
    }

    private GameOutcome outcome(boolean check, boolean canMove, Square king, Color turn) {
        GameStatus status = canMove ? check ? GameStatus.CHECK : GameStatus.IN_PROGRESS
                : check ? GameStatus.CHECKMATE : GameStatus.STALEMATE;
        return new GameOutcome(status, check && !canMove ? opposite(turn) : null, check ? king : null);
    }
}
