package software.ulpgc.chess.architecture.application.usecases;

import software.ulpgc.chess.architecture.application.Operation;
import software.ulpgc.chess.architecture.application.model.GameError;
import software.ulpgc.chess.architecture.application.model.GameResult;
import software.ulpgc.chess.architecture.application.model.Position;
import software.ulpgc.chess.architecture.application.ports.GameRepository;
import software.ulpgc.chess.architecture.application.ports.PositionDeserializer;

public class UpdateGameUseCase implements Operation<UpdateGameUseCase.Input, GameResult> {
    public record Input(String id, String fen) {}

    private final GameRepository repository;
    private final PositionDeserializer deserializer;

    public UpdateGameUseCase(GameRepository repository, PositionDeserializer deserializer) {
        this.repository = repository;
        this.deserializer = deserializer;
    }

    @Override
    public GameResult execute(Input input) {
        return input == null ? GameResult.failure(GameError.INVALID_POSITION) : execute(input.id(), input.fen());
    }

    public GameResult execute(String id, String value) {
        if (id == null || id.isBlank()) return GameResult.failure(GameError.GAME_NOT_FOUND);
        try {
            if (repository.findById(id).isEmpty()) return GameResult.failure(GameError.GAME_NOT_FOUND);
        } catch (RuntimeException exception) {
            return GameResult.failure(GameError.INTERNAL_ERROR);
        }
        if (value == null || value.isBlank()) return GameResult.failure(GameError.INVALID_POSITION);

        Position position;
        try {
            position = deserializer.deserialize(value);
        } catch (RuntimeException exception) {
            return GameResult.failure(GameError.INVALID_POSITION);
        }
        try {
            return repository.update(id, current -> current.replacePosition(position))
                    .map(GameResult::success)
                    .orElseGet(() -> GameResult.failure(GameError.GAME_NOT_FOUND));
        } catch (RuntimeException exception) {
            return GameResult.failure(GameError.INTERNAL_ERROR);
        }
    }
}
