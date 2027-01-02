package software.ulpgc.chess.architecture.application.usecases;

import org.junit.jupiter.api.*;
import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.architecture.application.model.*;
import software.ulpgc.chess.infrastructure.adapters.*;
import java.util.concurrent.Executors;
import static org.junit.jupiter.api.Assertions.*;

class GameAgreementTest {
    private final InMemoryGameRepository games = new InMemoryGameRepository();
    private final MoveRules rules = new MoveRules();
    private final ApplyGameActionUseCase actions = new ApplyGameActionUseCase(games, rules);
    private final MakeMoveUseCase moves = new MakeMoveUseCase(games, rules);
    private final FenPositionDeserializer positions = new FenPositionDeserializer(new FenBoardDeserializer(), new FenStateDeserializer());
    private final Move move = new Move(Square.at("e2"), Square.at("e4"));

    @BeforeEach void start() { games.save(new Game("g", positions.deserialize("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"))); }

    @Test void resignationPreservesTheBoardAndHistoryAndBlocksEveryMovementEndpoint() {
        var initial = games.findById("g").orElseThrow();
        var resigned = action(Color.White, GameAction.RESIGN).game();
        assertEquals(GameStatus.RESIGNED, resigned.resolution().status());
        assertEquals(Color.Black, resigned.resolution().winner());
        assertEquals(initial.position(), resigned.position());
        assertEquals(initial.history(), resigned.history());
        assertEquals(resigned, action(Color.White, GameAction.RESIGN).game());
        assertEquals(GameError.GAME_FINISHED, moves.execute("g", move).error());
        assertEquals(GameError.GAME_FINISHED, new CheckMoveUseCase(games, rules).execute(new CheckMoveUseCase.Input("g", move)).error());
        assertTrue(new GetLegalMovesUseCase(games, rules).execute("g", move.from()).destinations().isEmpty());
        assertEquals(GameError.GAME_FINISHED, action(Color.Black, GameAction.RESIGN).error());
    }

    @Test void onlyTheOpponentMayAcceptOrDeclineAndAcceptingRequiresAnOffer() {
        assertEquals(GameError.NO_DRAW_OFFER, action(Color.Black, GameAction.ACCEPT_DRAW).error());
        assertEquals(Color.White, action(Color.White, GameAction.OFFER_DRAW).game().drawOffer());
        assertEquals(GameError.OWN_DRAW_OFFER, action(Color.White, GameAction.ACCEPT_DRAW).error());
        assertEquals(GameError.DRAW_OFFER_PENDING, action(Color.Black, GameAction.OFFER_DRAW).error());
        assertNull(action(Color.Black, GameAction.DECLINE_DRAW).game().drawOffer());
        action(Color.White, GameAction.OFFER_DRAW);
        var accepted = action(Color.Black, GameAction.ACCEPT_DRAW).game();
        assertEquals(GameStatus.DRAW_AGREED, accepted.resolution().status());
        assertNull(accepted.resolution().winner()); assertNull(accepted.drawOffer());
        assertEquals(accepted, action(Color.Black, GameAction.ACCEPT_DRAW).game());
        assertEquals(GameError.GAME_FINISHED, moves.execute("g", move).error());
    }

    @Test void anOpponentsMoveDeclinesTheOfferButTheOfferingPlayersMoveKeepsItPending() {
        action(Color.White, GameAction.OFFER_DRAW);
        assertEquals(Color.White, moves.execute("g", move).game().drawOffer());
        assertNull(moves.execute("g", new Move(Square.at("e7"), Square.at("e5"))).game().drawOffer());
        assertEquals(GameError.NO_DRAW_OFFER, action(Color.Black, GameAction.ACCEPT_DRAW).error());
    }

    @Test void finishedBoardsAndInvalidActionsCannotChangeTheResult() {
        games.save(new Game("mate", positions.deserialize("7k/6Q1/5K2/8/8/8/8/8 b - - 0 1")));
        assertEquals(GameError.GAME_FINISHED, actions.execute(new ApplyGameActionUseCase.Input("mate", Color.White, GameAction.RESIGN)).error());
        assertEquals(GameError.INVALID_ACTION, actions.execute(new ApplyGameActionUseCase.Input("g", null, GameAction.OFFER_DRAW)).error());
        assertEquals(GameError.GAME_NOT_FOUND, actions.execute(new ApplyGameActionUseCase.Input("missing", Color.White, GameAction.RESIGN)).error());
    }

    @Test void simultaneousResignationsKeepOneStableWinner() throws Exception {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var white = executor.submit(() -> action(Color.White, GameAction.RESIGN));
            var black = executor.submit(() -> action(Color.Black, GameAction.RESIGN));
            assertNotEquals(white.get().succeeded(), black.get().succeeded());
            var stored = games.findById("g").orElseThrow();
            assertEquals(GameStatus.RESIGNED, stored.resolution().status());
            assertEquals(GameError.GAME_FINISHED, moves.execute("g", move).error());
            assertEquals(stored, games.findById("g").orElseThrow());
        }
    }

    private GameResult action(Color actor, GameAction action) { return actions.execute(new ApplyGameActionUseCase.Input("g", actor, action)); }
}
