package software.ulpgc.chess.infrastructure.adapters.persistence.pgn;

import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.architecture.application.model.*;

public final class SanNotation {
    private final MoveRules rules;
    private final SanDisambiguation disambiguation;

    public SanNotation(MoveRules rules) {
        this.rules = rules;
        this.disambiguation = new SanDisambiguation(rules);
    }

    public String write(Position before, Move move, Position after) {
        if (!rules.apply(before, move).equals(after)) throw new IllegalArgumentException("Inconsistent move history");
        Piece piece = before.board().pieceAt(move.from());
        return base(before, move, piece, after) + suffix(after);
    }

    public Move read(Position position, String san) {
        return new SanMoveParser(rules, this).read(position, san);
    }

    private String base(Position before, Move move, Piece piece, Position after) {
        if (PgnSquares.castle(piece, move)) return move.to().file().ordinal() > move.from().file().ordinal() ? "O-O" : "O-O-O";
        boolean capture = before.board().pieceAt(move.to()) != null || piece.isPawn() && move.from().file() != move.to().file();
        String origin = piece.isPawn() ? capture ? String.valueOf(move.from().file().getSymbol()) : ""
                : PgnSquares.letter(piece) + disambiguation.of(before, move, piece);
        String promotion = PgnSquares.promotes(piece, move.to()) ? "=" + PgnSquares.letter(after.board().pieceAt(move.to())) : "";
        return origin + (capture ? "x" : "") + PgnSquares.coordinate(move.to()) + promotion;
    }

    private String suffix(Position position) {
        return switch (rules.evaluate(position).status()) {
            case CHECK -> "+";
            case CHECKMATE -> "#";
            default -> "";
        };
    }
}
