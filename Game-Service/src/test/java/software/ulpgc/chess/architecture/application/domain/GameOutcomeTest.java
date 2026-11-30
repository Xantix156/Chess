package software.ulpgc.chess.architecture.application.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import software.ulpgc.chess.architecture.application.model.*;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GameOutcomeTest {
    private final MoveRules rules = new MoveRules();

    @Test
    void initialPositionIsOngoingAndEvaluationDoesNotChangeIt() {
        Position position = new Position(Board.initial(), state(Color.White));
        GameOutcome outcome = rules.evaluate(position);
        assertEquals(GameStatus.IN_PROGRESS, outcome.status());
        assertFalse(outcome.finished());
        assertNull(outcome.winner());
        assertNull(outcome.checkedKing());
        assertEquals(Piece.WhitePawn, position.board().pieceAt(Square.at("e2")));
        assertEquals(Color.White, position.state().turn());
        assertEquals(outcome, rules.evaluate(position));
    }

    @ParameterizedTest
    @CsvSource({"Black,h8,g7,f6,White", "White,h1,g2,f3,Black"})
    void checkmateDeclaresTheOppositeColorWinner(Color turn, String king, String queen, String defendingKing, Color winner) {
        Position position = position(turn, king + ":" + turn + "King", queen + ":" + winner + "Queen", defendingKing + ":" + winner + "King");
        var outcome = rules.evaluate(position);
        assertEquals(GameStatus.CHECKMATE, outcome.status());
        assertTrue(outcome.finished());
        assertEquals(winner, outcome.winner());
        assertEquals(Square.at(king), outcome.checkedKing());
    }

    @ParameterizedTest
    @CsvSource({"Black,h8,f7,f6,White", "White,h1,f2,f3,Black"})
    void noMovesWithoutCheckIsStalemateWithoutAWinner(Color turn, String king, String queen, String defendingKing, Color other) {
        var outcome = rules.evaluate(position(turn, king + ":" + turn + "King", queen + ":" + other + "Queen", defendingKing + ":" + other + "King"));
        assertEquals(GameStatus.STALEMATE, outcome.status());
        assertTrue(outcome.finished());
        assertNull(outcome.winner());
        assertNull(outcome.checkedKing());
    }

    @Test
    void aBlockingMoveByAnotherPiecePreventsMateEvenIfTheKingCannotMove() {
        Position position = position(Color.White, "h1:WhiteKing", "f1:WhiteBishop", "f3:BlackQueen", "a2:BlackRook", "g8:BlackRook", "a8:BlackKing");
        assertTrue(rules.legalDestinations(position, Square.at("h1")).isEmpty());
        assertTrue(rules.legalDestinations(position, Square.at("f1")).contains(Square.at("g2")));
        var outcome = rules.evaluate(position);
        assertEquals(GameStatus.CHECK, outcome.status());
        assertFalse(outcome.finished());
        assertEquals(Square.at("h1"), outcome.checkedKing());
    }

    @Test
    void capturingTheAttackerCanEscapeCheck() {
        Position position = position(Color.White, "a1:WhiteKing", "a2:BlackRook", "h8:BlackKing");
        assertEquals(GameStatus.CHECK, rules.evaluate(position).status());
        var next = rules.apply(position, new Move(Square.at("a1"), Square.at("a2")));
        assertEquals(GameStatus.IN_PROGRESS, rules.evaluate(next).status());
    }

    @Test
    void promotionChoiceAffectsWhetherThePositionIsStalemateOrCheck() {
        Position position = position(Color.White, "c6:WhiteKing", "c7:WhitePawn", "a7:BlackKing");
        Position queen = rules.apply(position, new Move(Square.at("c7"), Square.at("c8"), Promotion.Queen));
        Position knight = rules.apply(position, new Move(Square.at("c7"), Square.at("c8"), Promotion.Knight));
        assertEquals(GameStatus.STALEMATE, rules.evaluate(queen).status());
        assertEquals(GameStatus.CHECK, rules.evaluate(knight).status());
    }

    @Test
    void missingOrDuplicateKingsAreNotMisreportedAsStalemate() {
        var missing = rules.evaluate(position(Color.White, "e1:WhiteKing"));
        var duplicate = rules.evaluate(position(Color.White, "e1:WhiteKing", "d1:WhiteKing", "e8:BlackKing"));
        assertEquals(GameStatus.UNPLAYABLE, missing.status());
        assertEquals(GameStatus.UNPLAYABLE, duplicate.status());
        assertFalse(missing.finished());
        assertFalse(duplicate.finished());
    }

    private Position position(Color turn, String... placements) {
        Map<Square, Piece> board = new HashMap<>();
        for (String placement : placements) {
            String[] parts = placement.split(":");
            board.put(Square.at(parts[0]), Piece.valueOf(parts[1]));
        }
        return new Position(new Board(board), state(turn));
    }

    private State state(Color color) { return new State(color, false, false, false, false, null, 0, 1); }
}
