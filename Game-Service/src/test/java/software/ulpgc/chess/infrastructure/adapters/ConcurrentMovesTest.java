package software.ulpgc.chess.infrastructure.adapters;

import org.junit.jupiter.api.Test;
import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.architecture.application.model.*;
import software.ulpgc.chess.architecture.application.usecases.MakeMoveUseCase;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ConcurrentMovesTest {
    @Test
    void twoWhiteMovesCannotBothApplyToTheSameTurn() throws Exception {
        var repository = new InMemoryGameRepository();
        repository.save(new Game("game-1", new Position(Board.initial(),
                new State(Color.White, true, true, true, true, null, 0, 1))));
        var cases = new MakeMoveUseCase(repository, new MoveRules());
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> { start.await(); return cases.execute("game-1", new Move(Square.at("e2"), Square.at("e4"))); });
            var second = executor.submit(() -> { start.await(); return cases.execute("game-1", new Move(Square.at("d2"), Square.at("d4"))); });
            start.countDown();
            var a = first.get(5, TimeUnit.SECONDS);
            var b = second.get(5, TimeUnit.SECONDS);
            assertNotEquals(a.succeeded(), b.succeeded());
            assertEquals(GameError.WRONG_TURN, a.succeeded() ? b.error() : a.error());
        }
        assertEquals(Color.Black, repository.findById("game-1").orElseThrow().position().state().turn());
    }
}
