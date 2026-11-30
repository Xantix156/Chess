package software.ulpgc.chess.architecture.application.usecases;

import software.ulpgc.chess.architecture.application.domain.InvalidMoveException;
import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.architecture.application.model.GameError;
import software.ulpgc.chess.architecture.application.model.LegalMovesResult;
import software.ulpgc.chess.architecture.application.model.Square;
import software.ulpgc.chess.architecture.application.ports.GameRepository;
import java.util.List;

public class GetLegalMovesUseCase {
    private final GameRepository repository;
    private final MoveRules rules;

    public GetLegalMovesUseCase(GameRepository repository, MoveRules rules) {
        this.repository = repository;
        this.rules = rules;
    }

    public LegalMovesResult execute(String id, Square from) {
        if (id == null || id.isBlank()) return LegalMovesResult.failure(GameError.GAME_NOT_FOUND);
        try {
            return repository.findById(id)
                    .map(game -> LegalMovesResult.success(rules.evaluate(game.position()).finished()
                            ? List.of() : rules.legalDestinations(game.position(), from)))
                    .orElseGet(() -> LegalMovesResult.failure(GameError.GAME_NOT_FOUND));
        } catch (InvalidMoveException exception) {
            return LegalMovesResult.failure(exception.error());
        } catch (RuntimeException exception) {
            return LegalMovesResult.failure(GameError.INTERNAL_ERROR);
        }
    }
}
