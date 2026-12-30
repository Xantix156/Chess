package software.ulpgc.chess.infrastructure.adapters.persistence.pgn;

import software.ulpgc.chess.architecture.application.domain.InvalidMoveException;
import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.architecture.application.model.*;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class SanMoveParser {
    private static final Pattern MOVE = Pattern.compile("([KQRBN]?)([a-h]?)([1-8]?)(x?)([a-h][1-8])(?:=([QRBN]))?[+#]?");
    private final MoveRules rules;
    private final SanNotation notation;

    SanMoveParser(MoveRules rules, SanNotation notation) {
        this.rules = rules;
        this.notation = notation;
    }

    Move read(Position position, String san) {
        if (san.matches("O-O(?:-O)?[+#]?")) return castling(position, san);
        Matcher match = MOVE.matcher(san);
        if (!match.matches()) throw new IllegalArgumentException("Invalid SAN move: " + san);
        List<Move> matches = candidates(position, match).stream().filter(move -> matches(position, move, san)).toList();
        if (matches.size() != 1) throw new IllegalArgumentException("Illegal or ambiguous SAN move: " + san);
        return matches.getFirst();
    }

    private List<Move> candidates(Position position, Matcher match) {
        List<Move> moves = new ArrayList<>();
        Square to = Square.at(match.group(5));
        Promotion promotion = promotion(match.group(6));
        for (Square from : PgnSquares.all()) {
            Piece piece = position.board().pieceAt(from);
            if (piece != null && piece.color() == position.state().turn() && origin(piece, from, match)) {
                moves.add(new Move(from, to, promotion));
            }
        }
        return moves;
    }

    private boolean origin(Piece piece, Square from, Matcher match) {
        return PgnSquares.letter(piece).equals(match.group(1))
                && (match.group(2).isEmpty() || match.group(2).equals(String.valueOf(from.file().getSymbol())))
                && (match.group(3).isEmpty() || match.group(3).equals(String.valueOf(from.rank().getValue())));
    }

    private Move castling(Position position, String san) {
        String rank = position.state().turn() == Color.White ? "1" : "8";
        Move move = new Move(Square.at("e" + rank), Square.at((san.startsWith("O-O-O") ? "c" : "g") + rank));
        if (!matches(position, move, san)) throw new IllegalArgumentException("Illegal castling move");
        return move;
    }

    private boolean matches(Position position, Move move, String san) {
        try {
            Position next = rules.apply(position, move);
            return notation.write(position, move, next).equals(san);
        } catch (InvalidMoveException exception) {
            return false;
        }
    }

    private Promotion promotion(String symbol) {
        if (symbol == null) return null;
        return switch (symbol) {
            case "Q" -> Promotion.Queen;
            case "R" -> Promotion.Rook;
            case "B" -> Promotion.Bishop;
            case "N" -> Promotion.Knight;
            default -> throw new IllegalArgumentException("Invalid promotion");
        };
    }
}
