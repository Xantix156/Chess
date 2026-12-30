package software.ulpgc.chess.architecture.application.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import software.ulpgc.chess.architecture.application.model.*;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MoveRulesTest {
    private final MoveRules rules = new MoveRules();

    @ParameterizedTest
    @CsvSource({"WhitePawn,d4,d5", "BlackPawn,d4,d3", "WhiteRook,d4,d7", "BlackRook,d4,a4",
            "WhiteBishop,d4,g7", "BlackBishop,d4,a7", "WhiteQueen,d4,g4", "BlackQueen,d4,f6",
            "WhiteKnight,d4,f5", "BlackKnight,d4,c2", "WhiteKing,d4,e4", "BlackKing,d4,e4"})
    void ordinaryMovementForEveryPieceAndColor(Piece piece, String from, String to) {
        Position position = position(piece.color(), from + ":" + piece);
        Position result = rules.apply(position, move(from, to));
        assertEquals(piece, result.board().pieceAt(Square.at(to)));
        assertNull(result.board().pieceAt(Square.at(from)));
        assertEquals(piece, position.board().pieceAt(Square.at(from)));
        assertNotEquals(piece.color(), result.state().turn());
    }

    @ParameterizedTest
    @CsvSource({"WhiteRook,d7", "BlackRook,a4", "WhiteBishop,g7", "BlackBishop,a7",
            "WhiteQueen,g4", "BlackQueen,f6"})
    void slidingPiecesCanCaptureAtTheEndOfAClearPath(Piece piece, String to) {
        Piece target = piece.color() == Color.White ? Piece.BlackPawn : Piece.WhitePawn;
        Position position = position(piece.color(), "d4:" + piece, to + ":" + target);
        Position result = rules.apply(position, move("d4", to));
        assertEquals(piece, result.board().pieceAt(Square.at(to)));
        assertNull(result.board().pieceAt(Square.at("d4")));
        assertEquals(0, result.state().halfmoveClock());
        assertEquals(target, position.board().pieceAt(Square.at(to)));
    }

    @ParameterizedTest
    @CsvSource({"White,e4,e5,e6,BlackPawn", "Black,e5,e4,e3,WhitePawn"})
    void kingCanEnterTheSquareInFrontOfAnEnemyPawn(Color turn, String from, String to, String pawnSquare, Piece pawn) {
        Position position = position(turn, from + ":" + turn + "King", pawnSquare + ":" + pawn);
        Position result = rules.apply(position, move(from, to));
        assertEquals(position.board().pieceAt(Square.at(from)), result.board().pieceAt(Square.at(to)));
        assertTrue(rules.legalDestinations(position, Square.at(from)).contains(Square.at(to)));
    }

    @Test
    void pawnDoubleStepAndFollowingMoveUpdateState() {
        Position start = new Position(Board.initial(), state(Color.White));
        Position white = rules.apply(start, move("e2", "e4"));
        assertEquals(Square.at("e3"), white.state().enPassantSquare());
        assertEquals(0, white.state().halfmoveClock());
        assertEquals(1, white.state().fullmoveNumber());
        Position black = rules.apply(white, move("b8", "c6"));
        assertNull(black.state().enPassantSquare());
        assertEquals(1, black.state().halfmoveClock());
        assertEquals(2, black.state().fullmoveNumber());
        assertEquals(Color.White, black.state().turn());
    }

    @Test
    void blackPawnDoubleStepAndCapture() {
        Position start = position(Color.Black, "e7:BlackPawn", "d4:WhitePawn");
        Position black = rules.apply(start, move("e7", "e5"));
        assertEquals(Square.at("e6"), black.state().enPassantSquare());
        Position white = rules.apply(black, move("d4", "e5"));
        assertEquals(Piece.WhitePawn, white.board().pieceAt(Square.at("e5")));
        assertNull(white.board().pieceAt(Square.at("d4")));
        assertEquals(0, white.state().halfmoveClock());
        assertNull(white.state().enPassantSquare());
    }

    @ParameterizedTest
    @CsvSource({"a1,a3", "c1,h6", "d1,d3", "b1,b3", "e2,e5", "e2,f3", "e1,e1", "e1,e2"})
    void rejectsBlockedOrInvalidMovesFromInitialPosition(String from, String to) {
        rejected(new Position(Board.initial(), state(Color.White)), from, to, GameError.INVALID_MOVE);
    }

    @Test
    void rejectsWrongTurnAndEmptyOrigin() {
        Position start = new Position(Board.initial(), state(Color.White));
        rejected(start, "e7", "e5", GameError.WRONG_TURN);
        rejected(start, "e3", "e4", GameError.INVALID_MOVE);
        assertEquals(GameError.INVALID_MOVE, assertThrows(InvalidMoveException.class,
                () -> rules.apply(start, null)).error());
    }

    @Test
    void pawnCannotJumpCaptureForwardOrMoveBackwards() {
        rejected(position(Color.White, "e2:WhitePawn", "e3:BlackPawn"), "e2", "e4", GameError.INVALID_MOVE);
        rejected(position(Color.White, "e2:WhitePawn", "e3:BlackPawn"), "e2", "e3", GameError.INVALID_MOVE);
        rejected(position(Color.White, "e4:WhitePawn"), "e4", "e3", GameError.INVALID_MOVE);
        rejected(position(Color.White, "e3:WhitePawn"), "e3", "e5", GameError.INVALID_MOVE);
    }

    @Test
    void knightCanJumpOverPieces() {
        Position result = rules.apply(new Position(Board.initial(), state(Color.White)), move("b1", "c3"));
        assertEquals(Piece.WhiteKnight, result.board().pieceAt(Square.at("c3")));
    }

    @Test
    void pinnedPieceMustKeepItsKingProtected() {
        Position pinned = position(Color.White, "e1:WhiteKing", "e2:WhiteRook", "e8:BlackRook", "a8:BlackKing");
        rejected(pinned, "e2", "f2", GameError.INVALID_MOVE);
        assertEquals(Piece.WhiteRook, rules.apply(pinned, move("e2", "e3")).board().pieceAt(Square.at("e3")));
    }

    @Test
    void kingCannotEnterPawnKnightOrKingAttacksOrCaptureDefendedPiece() {
        rejected(position(Color.White, "e4:WhiteKing", "d6:BlackPawn"), "e4", "e5", GameError.INVALID_MOVE);
        rejected(position(Color.White, "d4:WhiteKing", "f6:BlackKnight"), "d4", "e4", GameError.INVALID_MOVE);
        rejected(position(Color.White, "e4:WhiteKing", "g6:BlackKing"), "e4", "f5", GameError.INVALID_MOVE);
        rejected(position(Color.White, "e4:WhiteKing", "e5:BlackPawn", "e8:BlackRook"), "e4", "e5", GameError.INVALID_MOVE);
    }

    @Test
    void mayEscapeCheckButCannotIgnoreItOrCaptureTheKing() {
        Position check = position(Color.White, "e1:WhiteKing", "e8:BlackRook", "a8:BlackKing", "b1:WhiteKnight");
        rejected(check, "b1", "c3", GameError.INVALID_MOVE);
        assertEquals(Piece.WhiteKing, rules.apply(check, move("e1", "f1")).board().pieceAt(Square.at("f1")));
        rejected(position(Color.White, "e4:WhiteKing", "e5:BlackKing"), "e4", "e5", GameError.INVALID_MOVE);
    }

    @Test
    void rookMovementAndCornerCaptureRemoveTheRelevantCastlingRights() {
        Position result = rules.apply(position(Color.White, "e1:WhiteKing", "h1:WhiteRook",
                "e8:BlackKing", "h8:BlackRook"), move("h1", "h8"));
        assertFalse(result.state().whiteKingSideCastling());
        assertFalse(result.state().blackKingSideCastling());
        assertTrue(result.state().whiteQueenSideCastling());
        assertTrue(result.state().blackQueenSideCastling());
        Position king = rules.apply(position(Color.White, "e1:WhiteKing", "e8:BlackKing"), move("e1", "f1"));
        assertFalse(king.state().whiteKingSideCastling());
        assertFalse(king.state().whiteQueenSideCastling());
    }

    @Test
    void specialMovesUpdateTheRelevantSquares() {
        Position castle = rules.apply(position(Color.White, "e1:WhiteKing", "h1:WhiteRook", "e8:BlackKing"), move("e1", "g1"));
        assertEquals(Piece.WhiteRook, castle.board().pieceAt(Square.at("f1")));
        assertEquals(Piece.WhiteQueen, rules.apply(position(Color.White, "b7:WhitePawn"), move("b7", "b8"))
                .board().pieceAt(Square.at("b8")));
        Position base = position(Color.White, "e5:WhitePawn", "d5:BlackPawn");
        State s = base.state();
        Position enPassant = new Position(base.board(), new State(s.turn(), false, false, false, false, Square.at("d6"), 0, 1));
        assertNull(rules.apply(enPassant, move("e5", "d6")).board().pieceAt(Square.at("d5")));
    }

    @Test
    void movingRequiresExactlyOneKingOfEachColor() {
        Position missing = new Position(new Board(Map.of(Square.at("e2"), Piece.WhitePawn)), state(Color.White));
        rejected(missing, "e2", "e4", GameError.INVALID_MOVE);
    }

    @Test
    void legalDestinationsIncludePawnStepsKnightJumpsAndCaptures() {
        Position initial = new Position(Board.initial(), state(Color.White));
        assertEquals(java.util.List.of(Square.at("e3"), Square.at("e4")),
                rules.legalDestinations(initial, Square.at("e2")));
        assertEquals(java.util.List.of(Square.at("a3"), Square.at("c3")),
                rules.legalDestinations(initial, Square.at("b1")));
        assertTrue(rules.legalDestinations(initial, Square.at("c1")).isEmpty());
        Position capture = position(Color.White, "e4:WhitePawn", "d5:BlackPawn", "e5:BlackPawn", "f5:BlackPawn");
        assertEquals(java.util.List.of(Square.at("d5"), Square.at("f5")),
                rules.legalDestinations(capture, Square.at("e4")));
        assertEquals(Piece.WhitePawn, initial.board().pieceAt(Square.at("e2")));
        assertEquals(Color.White, initial.state().turn());
    }

    @Test
    void legalDestinationsRespectPinsCheckAndIncludeSpecialMoves() {
        Position pinned = position(Color.White, "e1:WhiteKing", "e2:WhiteRook", "e8:BlackRook", "a8:BlackKing");
        var rookTargets = rules.legalDestinations(pinned, Square.at("e2"));
        assertFalse(rookTargets.contains(Square.at("d2")));
        assertTrue(rookTargets.contains(Square.at("e3")));
        Position check = position(Color.White, "e1:WhiteKing", "e8:BlackRook", "a8:BlackKing");
        var kingTargets = rules.legalDestinations(check, Square.at("e1"));
        assertFalse(kingTargets.contains(Square.at("e2")));
        assertTrue(kingTargets.contains(Square.at("d1")));
        Position castling = position(Color.White, "e1:WhiteKing", "h1:WhiteRook", "e8:BlackKing");
        assertTrue(rules.legalDestinations(castling, Square.at("e1")).contains(Square.at("g1")));
        assertTrue(rules.legalDestinations(position(Color.White, "b7:WhitePawn"), Square.at("b7")).contains(Square.at("b8")));
    }

    private Position position(Color turn, String... placements) {
        Map<Square, Piece> board = new HashMap<>();
        for (String placement : placements) {
            String[] parts = placement.split(":");
            board.put(Square.at(parts[0]), Piece.valueOf(parts[1]));
        }
        if (!board.containsValue(Piece.WhiteKing)) board.put(Square.at("a1"), Piece.WhiteKing);
        if (!board.containsValue(Piece.BlackKing)) board.put(Square.at("h8"), Piece.BlackKing);
        return new Position(new Board(board), state(turn));
    }

    private State state(Color turn) { return new State(turn, true, true, true, true, null, 8, 1); }
    private Move move(String from, String to) { return new Move(Square.at(from), Square.at(to)); }
    private void rejected(Position position, String from, String to, GameError error) {
        assertEquals(error, assertThrows(InvalidMoveException.class, () -> rules.apply(position, move(from, to))).error());
    }
}
