package software.ulpgc.chess.architecture.application.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import software.ulpgc.chess.architecture.application.model.*;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SpecialMovesTest {
    private final MoveRules rules = new MoveRules();

    @ParameterizedTest
    @CsvSource({"White,e1,g1,h1,f1", "White,e1,c1,a1,d1", "Black,e8,g8,h8,f8", "Black,e8,c8,a8,d8"})
    void castlesBothSidesForBothColors(Color color, String from, String to, String rookFrom, String rookTo) {
        Piece rook = color == Color.White ? Piece.WhiteRook : Piece.BlackRook;
        Piece king = color == Color.White ? Piece.WhiteKing : Piece.BlackKing;
        Position start = position(color, true, rookFrom + ":" + rook);
        assertTrue(rules.legalDestinations(start, Square.at(from)).contains(Square.at(to)));
        Position next = rules.apply(start, move(from, to));
        assertEquals(king, next.board().pieceAt(Square.at(to)));
        assertEquals(rook, next.board().pieceAt(Square.at(rookTo)));
        assertNull(next.board().pieceAt(Square.at(from)));
        assertNull(next.board().pieceAt(Square.at(rookFrom)));
        assertEquals(king, start.board().pieceAt(Square.at(from)));
        assertEquals(9, next.state().halfmoveClock());
        assertEquals(color == Color.Black ? 2 : 1, next.state().fullmoveNumber());
        assertNotEquals(color, next.state().turn());
        assertFalse(color == Color.White ? next.state().whiteKingSideCastling() : next.state().blackKingSideCastling());
        assertFalse(color == Color.White ? next.state().whiteQueenSideCastling() : next.state().blackQueenSideCastling());
    }

    @Test
    void rejectsCastlingWithoutRightsRookOrClearPath() {
        rejected(position(Color.White, false, "h1:WhiteRook"), "e1", "g1");
        rejected(position(Color.White, true), "e1", "g1");
        rejected(position(Color.White, true, "h1:BlackRook"), "e1", "g1");
        rejected(position(Color.White, true, "h1:WhiteRook", "f1:WhiteBishop"), "e1", "g1");
        rejected(position(Color.White, true, "a1:WhiteRook", "b1:WhiteKnight"), "e1", "c1");
        rejected(position(Color.White, true, "d1:WhiteKing", "h1:WhiteRook"), "d1", "f1");
        rejected(position(Color.White, true, "e2:WhiteKing", "h2:WhiteRook"), "e2", "g2");
    }

    @ParameterizedTest
    @CsvSource({"e7:BlackRook", "f8:BlackRook", "g8:BlackRook", "e2:BlackPawn", "h2:BlackKnight"})
    void kingCannotCastleFromThroughOrIntoAttack(String attacker) {
        rejected(position(Color.White, true, "h1:WhiteRook", attacker), "e1", "g1");
    }

    @Test
    void attacksOnTheRookOrQueensideBFileDoNotPreventCastling() {
        assertEquals(Piece.WhiteKing, rules.apply(position(Color.White, true, "h1:WhiteRook", "h8:BlackRook"), move("e1", "g1"))
                .board().pieceAt(Square.at("g1")));
        assertEquals(Piece.WhiteKing, rules.apply(position(Color.White, true, "a1:WhiteRook", "b8:BlackRook"), move("e1", "c1"))
                .board().pieceAt(Square.at("c1")));
    }

    @Test
    void returningARookToItsCornerDoesNotRestoreCastling() {
        Position start = position(Color.White, true, "h1:WhiteRook");
        Position next = rules.apply(start, move("h1", "h2"));
        next = rules.apply(next, move("e8", "f8"));
        next = rules.apply(next, move("h2", "h1"));
        next = rules.apply(next, move("f8", "e8"));
        rejected(next, "e1", "g1");
    }

    @ParameterizedTest
    @CsvSource({"Black,d7,d5,e5,d6,WhitePawn", "White,e2,e4,d4,e3,BlackPawn"})
    void enPassantRemovesThePawnOnItsActualSquare(Color turn, String from, String to,
                                                  String capturer, String destination, Piece pawn) {
        Piece advancing = turn == Color.White ? Piece.WhitePawn : Piece.BlackPawn;
        Position start = position(turn, false, from + ":" + advancing, capturer + ":" + pawn);
        Position doubleStep = rules.apply(start, move(from, to));
        assertTrue(rules.legalDestinations(doubleStep, Square.at(capturer)).contains(Square.at(destination)));
        Position captured = rules.apply(doubleStep, move(capturer, destination));
        assertEquals(pawn, captured.board().pieceAt(Square.at(destination)));
        assertNull(captured.board().pieceAt(Square.at(to)));
        assertNull(captured.board().pieceAt(Square.at(capturer)));
        assertNull(captured.state().enPassantSquare());
        assertEquals(0, captured.state().halfmoveClock());
        assertEquals(advancing, doubleStep.board().pieceAt(Square.at(to)));
    }

    @Test
    void enPassantExpiresAndCannotExposeTheKing() {
        Position next = rules.apply(position(Color.Black, false, "d7:BlackPawn", "e5:WhitePawn"), move("d7", "d5"));
        next = rules.apply(next, move("e1", "f1"));
        next = rules.apply(next, move("e8", "f8"));
        rejected(next, "e5", "d6");
        Position pinned = withEnPassant(position(Color.White, false, "h5:WhiteKing", "g5:WhitePawn", "f5:BlackPawn", "a5:BlackRook"), "f6");
        rejected(pinned, "g5", "f6");
        assertFalse(rules.legalDestinations(pinned, Square.at("g5")).contains(Square.at("f6")));
    }

    @Test
    void enPassantRequiresAnAdjacentEnemyPawnAndTheCorrectRank() {
        rejected(withEnPassant(position(Color.White, false, "e5:WhitePawn"), "d6"), "e5", "d6");
        rejected(withEnPassant(position(Color.White, false, "e5:WhitePawn", "d5:BlackRook"), "d6"), "e5", "d6");
        rejected(withEnPassant(position(Color.White, false, "e5:WhitePawn", "d5:WhitePawn"), "d6"), "e5", "d6");
        rejected(withEnPassant(position(Color.White, false, "e4:WhitePawn", "d4:BlackPawn"), "d5"), "e4", "d5");
    }

    @ParameterizedTest
    @CsvSource({"White,b7,b8,Queen", "White,b7,b8,Rook", "White,b7,b8,Bishop", "White,b7,b8,Knight",
            "Black,b2,b1,Queen", "Black,b2,b1,Rook", "Black,b2,b1,Bishop", "Black,b2,b1,Knight"})
    void promotesToEveryPieceForBothColors(Color color, String from, String to, Promotion promotion) {
        Piece pawn = color == Color.White ? Piece.WhitePawn : Piece.BlackPawn;
        Position start = position(color, false, from + ":" + pawn);
        Position next = rules.apply(start, new Move(Square.at(from), Square.at(to), promotion));
        assertEquals(promotion.piece(color), next.board().pieceAt(Square.at(to)));
        assertNull(next.board().pieceAt(Square.at(from)));
        assertEquals(pawn, start.board().pieceAt(Square.at(from)));
        assertEquals(0, next.state().halfmoveClock());
        assertNotEquals(color, next.state().turn());
    }

    @Test
    void promotionCanCaptureAndInvalidPromotionMetadataIsRejected() {
        Position next = rules.apply(position(Color.White, true, "b7:WhitePawn", "a8:BlackRook"),
                new Move(Square.at("b7"), Square.at("a8"), Promotion.Knight));
        assertEquals(Piece.WhiteKnight, next.board().pieceAt(Square.at("a8")));
        assertFalse(next.state().blackQueenSideCastling());
        Position defaultQueen = rules.apply(position(Color.Black, false, "b2:BlackPawn"), move("b2", "b1"));
        assertEquals(Piece.BlackQueen, defaultQueen.board().pieceAt(Square.at("b1")));
        assertThrows(InvalidMoveException.class, () -> rules.apply(position(Color.White, false, "e2:WhitePawn"),
                new Move(Square.at("e2"), Square.at("e4"), Promotion.Queen)));
        assertThrows(InvalidMoveException.class, () -> rules.apply(position(Color.White, false, "b1:WhiteKnight"),
                new Move(Square.at("b1"), Square.at("c3"), Promotion.Queen)));
    }

    private Position position(Color turn, boolean rights, String... placements) {
        Map<Square, Piece> board = new HashMap<>();
        for (String placement : placements) {
            String[] parts = placement.split(":");
            board.put(Square.at(parts[0]), Piece.valueOf(parts[1]));
        }
        if (!board.containsValue(Piece.WhiteKing)) board.put(Square.at("e1"), Piece.WhiteKing);
        if (!board.containsValue(Piece.BlackKing)) board.put(Square.at("e8"), Piece.BlackKing);
        return new Position(new Board(board), new State(turn, rights, rights, rights, rights, null, 8, 1));
    }

    private Position withEnPassant(Position position, String target) {
        return new Position(position.board(), new State(position.state().turn(), false, false, false, false, Square.at(target), 0, 1));
    }

    private Move move(String from, String to) { return new Move(Square.at(from), Square.at(to)); }
    private void rejected(Position position, String from, String to) {
        assertEquals(GameError.INVALID_MOVE, assertThrows(InvalidMoveException.class, () -> rules.apply(position, move(from, to))).error());
    }
}
