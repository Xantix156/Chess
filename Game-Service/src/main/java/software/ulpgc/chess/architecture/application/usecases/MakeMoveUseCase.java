package software.ulpgc.chess.architecture.application.usecases;

import software.ulpgc.chess.architecture.application.domain.InvalidMoveException;
import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.architecture.application.model.Game;
import software.ulpgc.chess.architecture.application.model.GameError;
import software.ulpgc.chess.architecture.application.model.GameResult;
import software.ulpgc.chess.architecture.application.model.Move;
import software.ulpgc.chess.architecture.application.ports.GameRepository;

public class MakeMoveUseCase {
    private final GameRepository repository;
    private final MoveRules rules;

    public MakeMoveUseCase(GameRepository repository, MoveRules rules) {
        this.repository = repository;
        this.rules = rules;
    }

    public GameResult execute(String id, Move move) {
        if (id == null || id.isBlank()) return GameResult.failure(GameError.GAME_NOT_FOUND);
        try {
            return repository.update(id, game -> {
                        if (rules.evaluate(game.position()).finished()) throw new InvalidMoveException(GameError.GAME_FINISHED);
                        return new Game(game.id(), rules.apply(game.position(), move));
                    })
                    .map(GameResult::success)
                    .orElseGet(() -> GameResult.failure(GameError.GAME_NOT_FOUND));
        } catch (InvalidMoveException exception) {
            return GameResult.failure(exception.error());
        } catch (RuntimeException exception) {
            return GameResult.failure(GameError.INTERNAL_ERROR);
        }
    }
}
