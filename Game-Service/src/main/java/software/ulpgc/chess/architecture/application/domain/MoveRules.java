package software.ulpgc.chess.architecture.application.domain;

import software.ulpgc.chess.architecture.application.model.*;
import java.util.List;
import static software.ulpgc.chess.architecture.application.domain.Squares.*;

public class MoveRules {
    private final PieceMovements movements = new PieceMovements();
    private final KingSafety safety = new KingSafety(movements);
    private final GameOutcomeEvaluator outcomes = new GameOutcomeEvaluator(safety);
    private final CastlingMove castling = new CastlingMove(safety);
    private final EnPassantMove enPassant = new EnPassantMove();
    private final MoveStateTransition states = new MoveStateTransition();

    public GameOutcome evaluate(Position position) {
        return outcomes.evaluate(position, this::legalDestinations);
    }

    public List<Square> legalDestinations(Position position, Square from) {
        requireOrigin(position, from);
        return Squares.all().stream().filter(to -> canApply(position, new Move(from, to))).toList();
    }

    public Position apply(Position position, Move move) {
        requireMove(position, move);
        Piece piece = position.board().pieceAt(move.from());
        requirePromotion(piece, move);
        MoveEffect effect = castling.matches(piece, move)
                ? new MoveEffect(castling.apply(position, move, piece), null)
                : ordinaryMove(position, move, piece);
        safety.requireSafe(effect.board(), piece.color());
        return new Position(effect.board(), states.next(position.state(), move, piece, effect.captured()));
    }

    private MoveEffect ordinaryMove(Position position, Move move, Piece piece) {
        Board board = position.board();
        Square capturedSquare = enPassant.capturedSquare(position, piece, move);
        if (capturedSquare == null && !movements.forPiece(piece).canMove(board, piece, move)) {
            throw new InvalidMoveException(GameError.INVALID_MOVE);
        }
        Board next = board.move(move.from(), move.to());
        Piece captured = board.pieceAt(capturedSquare == null ? move.to() : capturedSquare);
        if (capturedSquare != null) next = next.without(capturedSquare);
        return new MoveEffect(promote(next, move, piece), captured);
    }

    private boolean canApply(Position position, Move move) {
        try {
            apply(position, move);
            return true;
        } catch (InvalidMoveException ignored) {
            return false;
        }
    }

    private void requireMove(Position position, Move move) {
        if (move == null || !valid(move.from()) || !valid(move.to()) || move.from().equals(move.to())) {
            throw new InvalidMoveException(GameError.INVALID_MOVE);
        }
        requireOrigin(position, move.from());
        Piece captured = position.board().pieceAt(move.to());
        if (!safety.playable(position.board())
                || captured != null && (captured.color() == position.state().turn() || captured.isKing())) {
            throw new InvalidMoveException(GameError.INVALID_MOVE);
        }
    }

    private void requireOrigin(Position position, Square from) {
        if (!valid(from) || position.board().pieceAt(from) == null) {
            throw new InvalidMoveException(GameError.INVALID_MOVE);
        }
        if (position.board().pieceAt(from).color() != position.state().turn()) {
            throw new InvalidMoveException(GameError.WRONG_TURN);
        }
    }

    private void requirePromotion(Piece piece, Move move) {
        if (move.promotion() != null && !promotes(piece, move)) {
            throw new InvalidMoveException(GameError.INVALID_MOVE);
        }
    }

    private Board promote(Board board, Move move, Piece piece) {
        if (!promotes(piece, move)) return board;
        Promotion promotion = move.promotion() == null ? Promotion.Queen : move.promotion();
        return board.withPiece(move.to(), promotion.piece(piece.color()));
    }

    private boolean promotes(Piece piece, Move move) {
        return piece.isPawn() && rank(move.to()) == (piece.color() == Color.White ? 8 : 1);
    }

    private record MoveEffect(Board board, Piece captured) {}
}
