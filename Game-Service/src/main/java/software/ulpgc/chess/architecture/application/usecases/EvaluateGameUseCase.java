package software.ulpgc.chess.architecture.application.usecases;

import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.architecture.application.model.GameError;
import software.ulpgc.chess.architecture.application.model.GameOutcomeResult;
import software.ulpgc.chess.architecture.application.model.Position;

public class EvaluateGameUseCase {
    private final MoveRules rules;

    public EvaluateGameUseCase(MoveRules rules) { this.rules = rules; }

    public GameOutcomeResult execute(Position position) {
        try {
            return GameOutcomeResult.success(rules.evaluate(position));
        } catch (RuntimeException exception) {
            return GameOutcomeResult.failure(GameError.INTERNAL_ERROR);
        }
    }
}
