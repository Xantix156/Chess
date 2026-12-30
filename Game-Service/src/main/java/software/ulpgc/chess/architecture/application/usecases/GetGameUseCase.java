package software.ulpgc.chess.architecture.application.usecases;

import software.ulpgc.chess.architecture.application.Operation;
import software.ulpgc.chess.architecture.application.model.GameError;
import software.ulpgc.chess.architecture.application.model.GameResult;
import software.ulpgc.chess.architecture.application.ports.GameRepository;

public class GetGameUseCase implements Operation<String, GameResult> {
    private final GameRepository repository;

    public GetGameUseCase(GameRepository repository) {
        this.repository = repository;
    }

    public GameResult execute(String id) {
        if (id == null || id.isBlank()) {
            return GameResult.failure(GameError.GAME_NOT_FOUND);
        }
        try {
            return repository.findById(id)
                    .map(GameResult::success)
                    .orElseGet(() -> GameResult.failure(GameError.GAME_NOT_FOUND));
        } catch (RuntimeException exception) {
            return GameResult.failure(GameError.INTERNAL_ERROR);
        }
    }
}
