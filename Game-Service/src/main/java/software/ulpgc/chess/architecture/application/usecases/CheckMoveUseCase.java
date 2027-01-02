package software.ulpgc.chess.architecture.application.usecases;

import software.ulpgc.chess.architecture.application.Operation;
import software.ulpgc.chess.architecture.application.domain.InvalidMoveException;
import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.architecture.application.domain.MoveValidator;
import software.ulpgc.chess.architecture.application.model.GameError;
import software.ulpgc.chess.architecture.application.model.GameResult;
import software.ulpgc.chess.architecture.application.model.Move;
import software.ulpgc.chess.architecture.application.ports.GameRepository;

public class CheckMoveUseCase implements Operation<CheckMoveUseCase.Input, GameResult> {
    public record Input(String id, Move move) {}

    private final GameRepository repository;
    private final MoveRules rules;
    private final MoveValidator validator;

    public CheckMoveUseCase(GameRepository repository, MoveRules rules) {
        this.repository = repository;
        this.rules = rules;
        this.validator = new MoveValidator(rules);
    }

    @Override
    public GameResult execute(Input input) {
        if (input == null || input.id() == null || input.id().isBlank()) {
            return GameResult.failure(GameError.GAME_NOT_FOUND);
        }
        try {
            var game = repository.findById(input.id());
            if (game.isEmpty()) return GameResult.failure(GameError.GAME_NOT_FOUND);
            if (game.get().resolution() != null) return GameResult.failure(GameError.GAME_FINISHED);
            validator.check(game.get().position(), input.move());
            rules.apply(game.get().position(), input.move());
            return GameResult.success(game.get());
        } catch (InvalidMoveException exception) {
            return GameResult.failure(exception.error());
        } catch (RuntimeException exception) {
            return GameResult.failure(GameError.INTERNAL_ERROR);
        }
    }
}
