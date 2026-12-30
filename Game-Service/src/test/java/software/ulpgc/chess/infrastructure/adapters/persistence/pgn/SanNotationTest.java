package software.ulpgc.chess.infrastructure.adapters.persistence.pgn;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.architecture.application.model.*;
import software.ulpgc.chess.infrastructure.adapters.*;

import static org.junit.jupiter.api.Assertions.*;

class SanNotationTest {
    private final MoveRules rules = new MoveRules();
    private final SanNotation notation = new SanNotation(rules);
    private final FenPositionDeserializer positions = new FenPositionDeserializer(new FenBoardDeserializer(), new FenStateDeserializer());

    @ParameterizedTest
    @CsvSource({
            "'7k/8/8/8/8/8/4P3/K7 w - - 0 1',e2,e4,,e4",
            "'7k/4p3/8/8/8/8/8/K7 b - - 0 1',e7,e5,,e5",
            "'7k/8/8/3p4/4P3/8/8/K7 w - - 0 1',e4,d5,,exd5",
            "'7k/8/8/3pP3/8/8/8/K7 w - d6 3 12',e5,d6,,exd6",
            "'7k/8/8/8/3Pp3/8/8/K7 b - d3 3 12',e4,d3,,exd3",
            "'4k3/8/8/8/8/8/8/4K2R w K - 5 12',e1,g1,,O-O",
            "'4k3/8/8/8/8/8/8/R3K3 w Q - 0 1',e1,c1,,O-O-O",
            "'4k2r/8/8/8/8/8/8/4K3 b k - 0 1',e8,g8,,O-O",
            "'7k/1P6/8/8/8/8/8/K7 w - - 0 1',b7,b8,Knight,b8=N",
            "'7k/1P6/8/8/8/8/8/K7 w - - 0 1',b7,b8,Queen,b8=Q+",
            "'7k/1P6/8/8/8/8/8/K7 w - - 0 1',b7,b8,Rook,b8=R+",
            "'7k/1P6/8/8/8/8/8/K7 w - - 0 1',b7,b8,Bishop,b8=B",
            "'7k/8/8/8/8/8/1p6/K7 b - - 0 1',b2,b1,Knight,b1=N",
            "'r6k/1P6/8/8/8/8/8/K7 w - - 0 1',b7,a8,Knight,bxa8=N",
            "'7k/8/8/8/8/8/8/KN3N2 w - - 0 1',b1,d2,,Nbd2",
            "'7k/8/8/8/8/R7/8/RK6 w - - 0 1',a1,a2,,R1a2",
            "'7k/8/8/8/8/3Q4/8/K2Q1Q2 w - - 0 1',d1,e2,,Qd1e2",
            "'2r4k/8/8/8/8/2N5/8/2K3N1 w - - 0 1',g1,e2,,Ne2",
            "'8/7k/8/8/8/8/8/R1K5 w - - 0 1',a1,a7,,Ra7+",
            "'7k/8/5KQ1/8/8/8/8/8 w - - 0 1',g6,g7,,Qg7#"
    })
    void writesCanonicalNotationAndReadsTheSameLegalMove(String fen, String from, String to, Promotion promotion, String san) {
        Position before = positions.deserialize(fen);
        Move move = new Move(Square.at(from), Square.at(to), promotion);
        Position after = rules.apply(before, move);
        assertEquals(san, notation.write(before, move, after));
        assertEquals(after, rules.apply(before, notation.read(before, san)));
    }

    @Test
    void rejectsAmbiguousIllegalOrIncorrectlyAnnotatedMoves() {
        Position ambiguous = positions.deserialize("7k/8/8/8/8/8/8/KN3N2 w - - 0 1");
        assertThrows(IllegalArgumentException.class, () -> notation.read(ambiguous, "Nd2"));
        Position pawn = positions.deserialize("7k/8/8/8/8/8/4P3/K7 w - - 0 1");
        for (String invalid : new String[]{"e5", "e4+", "exe4", "O-O", "e4=Q", "not-a-move"}) {
            assertThrows(IllegalArgumentException.class, () -> notation.read(pawn, invalid), invalid);
        }
    }

    @Test
    void refusesToSerializeAnEventWhoseResultDoesNotMatchTheMove() {
        Position position = positions.deserialize("7k/8/8/8/8/8/4P3/K7 w - - 0 1");
        assertThrows(IllegalArgumentException.class, () -> notation.write(position,
                new Move(Square.at("e2"), Square.at("e4")), position));
    }
}
