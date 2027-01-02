package software.ulpgc.chess.infrastructure.adapters.persistence.pgn;

import org.junit.jupiter.api.Test;
import software.ulpgc.chess.architecture.application.domain.*;
import software.ulpgc.chess.architecture.application.model.*;
import software.ulpgc.chess.infrastructure.adapters.*;
import static org.junit.jupiter.api.Assertions.*;

class PgnAgreementTest {
    private final MoveRules rules = new MoveRules();
    private final GameAgreementRules agreements = new GameAgreementRules(rules);
    private final FenPositionDeserializer positions = new FenPositionDeserializer(new FenBoardDeserializer(), new FenStateDeserializer());
    private final PgnGameSerializer writer = new PgnGameSerializer(rules);
    private final PgnGameDeserializer reader = new PgnGameDeserializer(positions, rules);
    private final Game initial = new Game("g", positions.deserialize("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"));

    @Test void pendingOffersResignationsAndAgreedDrawsRoundTripWithoutInventingMoves() {
        var offer = agreements.apply(initial, Color.Black, GameAction.OFFER_DRAW);
        var draw = agreements.apply(offer, Color.White, GameAction.ACCEPT_DRAW);
        var resigned = agreements.apply(initial, Color.Black, GameAction.RESIGN);
        for (var game : new Game[]{initial, offer, draw, resigned}) {
            assertEquals(game, reader.deserialize(writer.serialize(game)));
            assertTrue(reader.deserialize(writer.serialize(game)).history().isEmpty());
        }
        assertTrue(writer.serialize(offer).contains("[DrawOfferedBy \"Black\"]"));
        assertTrue(writer.serialize(draw).contains("[Ending \"DRAW_AGREED\"]"));
        assertTrue(writer.serialize(draw).stripTrailing().endsWith("1/2-1/2"));
        assertTrue(writer.serialize(resigned).stripTrailing().endsWith("1-0"));
    }

    @Test void inconsistentEndingsAndOffersAreRejectedWhileOldPgnFilesRemainReadable() {
        var resigned = writer.serialize(agreements.apply(initial, Color.White, GameAction.RESIGN));
        assertThrows(IllegalArgumentException.class, () -> reader.deserialize(resigned.replace("RESIGNED", "DRAW_AGREED")));
        assertThrows(IllegalArgumentException.class, () -> reader.deserialize(resigned.replace("[Ending \"RESIGNED\"]", "")));
        assertThrows(IllegalArgumentException.class, () -> reader.deserialize(resigned.replace("[Ending \"RESIGNED\"]", "[Ending \"RESIGNED\"]\n[DrawOfferedBy \"White\"]")));
        assertEquals(initial, reader.deserialize(writer.serialize(initial)));
    }
}
