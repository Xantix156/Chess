package software.ulpgc.chess.architecture.application.domain;

import software.ulpgc.chess.architecture.application.model.Board;
import software.ulpgc.chess.architecture.application.model.Color;
import software.ulpgc.chess.architecture.application.model.File;
import software.ulpgc.chess.architecture.application.model.GameError;
import software.ulpgc.chess.architecture.application.model.GameOutcome;
import software.ulpgc.chess.architecture.application.model.GameStatus;
import software.ulpgc.chess.architecture.application.model.Move;
import software.ulpgc.chess.architecture.application.model.Piece;
import software.ulpgc.chess.architecture.application.model.Position;
import software.ulpgc.chess.architecture.application.model.Promotion;
import software.ulpgc.chess.architecture.application.model.Rank;
import software.ulpgc.chess.architecture.application.model.Square;
import software.ulpgc.chess.architecture.application.model.State;

import java.util.ArrayList;
import java.util.List;

public class MoveRules {
    public GameOutcome evaluate(Position position) {
        Board board = position.board();
        if (kingSquare(board, Color.White) == null || kingSquare(board, Color.Black) == null) {
            return new GameOutcome(GameStatus.UNPLAYABLE, null, null);
        }
        Color turn = position.state().turn();
        Square king = kingSquare(board, turn);
        boolean check = isAttacked(board, king, opposite(turn));
        for (File file : File.values()) {
            for (Rank rank : Rank.values()) {
                Square from = new Square(file, rank);
                Piece piece = board.pieceAt(from);
                if (piece != null && piece.color() == turn && !legalDestinations(position, from).isEmpty()) {
                    return new GameOutcome(check ? GameStatus.CHECK : GameStatus.IN_PROGRESS, null, check ? king : null);
                }
            }
        }
        return new GameOutcome(check ? GameStatus.CHECKMATE : GameStatus.STALEMATE,
                check ? opposite(turn) : null, check ? king : null);
    }

    public List<Square> legalDestinations(Position position, Square from) {
        if (!valid(from) || position.board().pieceAt(from) == null) {
            throw new InvalidMoveException(GameError.INVALID_MOVE);
        }
        if (position.board().pieceAt(from).color() != position.state().turn()) {
            throw new InvalidMoveException(GameError.WRONG_TURN);
        }
        List<Square> destinations = new ArrayList<>();
        for (File file : File.values()) {
            for (Rank rank : Rank.values()) {
                Square to = new Square(file, rank);
                try {
                    apply(position, new Move(from, to));
                    destinations.add(to);
                } catch (InvalidMoveException ignored) {
                    // Use the same legality checks as an actual move, without changing the position.
                }
            }
        }
        return List.copyOf(destinations);
    }

    public Position apply(Position position, Move move) {
        if (move == null || !valid(move.from()) || !valid(move.to()) || move.from().equals(move.to())) {
            throw new InvalidMoveException(GameError.INVALID_MOVE);
        }
        Board board = position.board();
        State state = position.state();
        Piece piece = board.pieceAt(move.from());
        Piece captured = board.pieceAt(move.to());
        if (piece == null) throw new InvalidMoveException(GameError.INVALID_MOVE);
        if (piece.color() != state.turn()) throw new InvalidMoveException(GameError.WRONG_TURN);
        if (captured != null && (captured.color() == piece.color() || captured.isKing())) {
            throw new InvalidMoveException(GameError.INVALID_MOVE);
        }
        if (kingSquare(board, Color.White) == null || kingSquare(board, Color.Black) == null) {
            throw new InvalidMoveException(GameError.INVALID_MOVE);
        }

        int dx = file(move.to()) - file(move.from());
        int dy = rank(move.to()) - rank(move.from());
        boolean promotes = piece.isPawn() && rank(move.to()) == (piece.color() == Color.White ? 8 : 1);
        if (move.promotion() != null && !promotes) throw new InvalidMoveException(GameError.INVALID_MOVE);
        Board nextBoard;
        if (piece.isKing() && Math.abs(dx) == 2 && dy == 0) {
            nextBoard = castle(board, state, piece, move);
        } else {
            Square enPassantCapture = enPassantCapture(board, state, piece, move, captured);
            boolean allowed = piece.isPawn()
                    ? enPassantCapture != null || pawnCanMove(board, piece, move, captured)
                    : attacks(board, piece, move.from(), move.to());
            if (!allowed) throw new InvalidMoveException(GameError.INVALID_MOVE);
            nextBoard = board.move(move.from(), move.to());
            if (enPassantCapture != null) {
                captured = board.pieceAt(enPassantCapture);
                nextBoard = nextBoard.without(enPassantCapture);
            }
            if (promotes) {
                Promotion promotion = move.promotion() == null ? Promotion.Queen : move.promotion();
                nextBoard = nextBoard.withPiece(move.to(), promotion.piece(piece.color()));
            }
        }
        if (isAttacked(nextBoard, kingSquare(nextBoard, piece.color()), opposite(piece.color()))) {
            throw new InvalidMoveException(GameError.INVALID_MOVE);
        }
        return new Position(nextBoard, nextState(state, move, piece, captured));
    }

    private Board castle(Board board, State state, Piece king, Move move) {
        int home = king.color() == Color.White ? 1 : 8;
        boolean kingSide = file(move.to()) == 6;
        boolean right = king.color() == Color.White
                ? kingSide ? state.whiteKingSideCastling() : state.whiteQueenSideCastling()
                : kingSide ? state.blackKingSideCastling() : state.blackQueenSideCastling();
        Square rookFrom = square(kingSide ? 7 : 0, home);
        Square crossed = square(kingSide ? 5 : 3, home);
        Piece rook = board.pieceAt(rookFrom);
        if (!move.from().equals(square(4, home)) || rank(move.to()) != home
                || !(file(move.to()) == 2 || kingSide) || !right
                || rook == null || !rook.isRook() || rook.color() != king.color()
                || !clearPath(board, move.from(), rookFrom)
                || isAttacked(board, move.from(), opposite(king.color()))
                || isAttacked(board.move(move.from(), crossed), crossed, opposite(king.color()))) {
            throw new InvalidMoveException(GameError.INVALID_MOVE);
        }
        return board.move(move.from(), move.to()).move(rookFrom, crossed);
    }

    private Square enPassantCapture(Board board, State state, Piece piece, Move move, Piece captured) {
        if (!piece.isPawn() || captured != null || !move.to().equals(state.enPassantSquare())
                || rank(move.from()) != (piece.color() == Color.White ? 5 : 4)
                || Math.abs(file(move.to()) - file(move.from())) != 1
                || rank(move.to()) - rank(move.from()) != direction(piece)) return null;
        Square square = square(file(move.to()), rank(move.from()));
        Piece pawn = board.pieceAt(square);
        return pawn != null && pawn.isPawn() && pawn.color() != piece.color() ? square : null;
    }

    private boolean pawnCanMove(Board board, Piece piece, Move move, Piece captured) {
        int dx = file(move.to()) - file(move.from());
        int dy = rank(move.to()) - rank(move.from());
        int direction = direction(piece);
        if (captured != null) return Math.abs(dx) == 1 && dy == direction;
        if (dx != 0) return false;
        if (dy == direction) return true;
        int start = piece.color() == Color.White ? 2 : 7;
        return rank(move.from()) == start && dy == 2 * direction
                && board.pieceAt(square(file(move.from()), start + direction)) == null;
    }

    private boolean attacks(Board board, Piece piece, Square from, Square to) {
        int dx = Math.abs(file(to) - file(from));
        int dy = Math.abs(rank(to) - rank(from));
        if (dx == 0 && dy == 0) return false;
        if (piece.isPawn()) return dx == 1 && rank(to) - rank(from) == direction(piece);
        if (piece.isKnight()) return dx * dy == 2;
        if (piece.isKing()) return Math.max(dx, dy) == 1;
        boolean line = piece.isRook() ? dx == 0 || dy == 0
                : piece.isBishop() ? dx == dy : dx == 0 || dy == 0 || dx == dy;
        return line && clearPath(board, from, to);
    }

    private boolean clearPath(Board board, Square from, Square to) {
        int stepX = Integer.signum(file(to) - file(from));
        int stepY = Integer.signum(rank(to) - rank(from));
        int x = file(from) + stepX;
        int y = rank(from) + stepY;
        while (x != file(to) || y != rank(to)) {
            if (board.pieceAt(square(x, y)) != null) return false;
            x += stepX;
            y += stepY;
        }
        return true;
    }

    private boolean isAttacked(Board board, Square target, Color attacker) {
        for (File file : File.values()) {
            for (Rank rank : Rank.values()) {
                Square from = new Square(file, rank);
                Piece piece = board.pieceAt(from);
                if (piece != null && piece.color() == attacker && attacks(board, piece, from, target)) return true;
            }
        }
        return false;
    }

    private Square kingSquare(Board board, Color color) {
        Square found = null;
        for (File file : File.values()) {
            for (Rank rank : Rank.values()) {
                Square square = new Square(file, rank);
                Piece piece = board.pieceAt(square);
                if (piece != null && piece.isKing() && piece.color() == color) {
                    if (found != null) return null;
                    found = square;
                }
            }
        }
        return found;
    }

    private State nextState(State state, Move move, Piece piece, Piece captured) {
        Square enPassant = piece.isPawn() && Math.abs(rank(move.to()) - rank(move.from())) == 2
                ? square(file(move.from()), (rank(move.from()) + rank(move.to())) / 2) : null;
        return new State(opposite(state.turn()),
                retains(state.whiteKingSideCastling(), Piece.WhiteKing, Piece.WhiteRook, "h1", move, piece, captured),
                retains(state.whiteQueenSideCastling(), Piece.WhiteKing, Piece.WhiteRook, "a1", move, piece, captured),
                retains(state.blackKingSideCastling(), Piece.BlackKing, Piece.BlackRook, "h8", move, piece, captured),
                retains(state.blackQueenSideCastling(), Piece.BlackKing, Piece.BlackRook, "a8", move, piece, captured),
                enPassant, piece.isPawn() || captured != null ? 0 : state.halfmoveClock() + 1,
                state.fullmoveNumber() + (state.turn() == Color.Black ? 1 : 0));
    }

    private boolean retains(boolean right, Piece king, Piece rook, String corner, Move move, Piece piece, Piece captured) {
        return right && piece != king && !(piece == rook && move.from().equals(Square.at(corner)))
                && !(captured == rook && move.to().equals(Square.at(corner)));
    }

    private boolean valid(Square square) { return square != null && square.file() != null && square.rank() != null; }
    private int file(Square square) { return square.file().getSymbol() - 'a'; }
    private int rank(Square square) { return square.rank().getValue(); }
    private int direction(Piece piece) { return piece.color() == Color.White ? 1 : -1; }
    private Color opposite(Color color) { return color == Color.White ? Color.Black : Color.White; }
    private Square square(int file, int rank) { return new Square(File.values()[file], Rank.values()[rank - 1]); }
}
