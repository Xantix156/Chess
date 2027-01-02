package software.ulpgc.chess.architecture.application.usecases;

import software.ulpgc.chess.architecture.application.domain.InvalidMoveException;
import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.architecture.application.domain.MoveValidator;
import software.ulpgc.chess.architecture.application.Operation;
import software.ulpgc.chess.architecture.application.model.GameError;
import software.ulpgc.chess.architecture.application.model.Game;
import software.ulpgc.chess.architecture.application.model.GameResult;
import software.ulpgc.chess.architecture.application.model.Move;
import software.ulpgc.chess.architecture.application.ports.GameRepository;

public class MakeMoveUseCase implements Operation<MakeMoveUseCase.Input, GameResult> {
    public record Input(String id, Move move) {}

    private final GameRepository repository;
    private final MoveRules rules;
    private final MoveValidator validator;

    public MakeMoveUseCase(GameRepository repository, MoveRules rules) {
        this.repository = repository;
        this.rules = rules;
        this.validator = new MoveValidator(rules);
    }

    @Override
    public GameResult execute(Input input) {
        return input == null ? GameResult.failure(GameError.INVALID_MOVE) : execute(input.id(), input.move());
    }

    public GameResult execute(String id, Move move) {
        if (id == null || id.isBlank()) return GameResult.failure(GameError.GAME_NOT_FOUND);
        try {
            return repository.update(id, game -> move(game, move))
                    .map(GameResult::success)
                    .orElseGet(() -> GameResult.failure(GameError.GAME_NOT_FOUND));
        } catch (InvalidMoveException exception) {
            return GameResult.failure(exception.error());
        } catch (RuntimeException exception) {
            return GameResult.failure(GameError.INTERNAL_ERROR);
        }
    }

    private Game move(Game game, Move move) {
        if (game.resolution() != null) throw new InvalidMoveException(GameError.GAME_FINISHED);
        var next = game.add(move, position -> rules.apply(position, move), validator);
        return rules.evaluate(next.position()).finished() ? next.withAgreement(null, null) : next;
    }
}
