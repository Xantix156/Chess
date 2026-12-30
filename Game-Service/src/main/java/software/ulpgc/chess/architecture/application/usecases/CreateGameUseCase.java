package software.ulpgc.chess.architecture.application.usecases;

import software.ulpgc.chess.architecture.application.Operation;
import software.ulpgc.chess.architecture.application.model.Game;
import software.ulpgc.chess.architecture.application.model.GameError;
import software.ulpgc.chess.architecture.application.model.GameResult;
import software.ulpgc.chess.architecture.application.model.Position;
import software.ulpgc.chess.architecture.application.ports.GameIdGenerator;
import software.ulpgc.chess.architecture.application.ports.GameRepository;
import software.ulpgc.chess.architecture.application.ports.PositionDeserializer;

public class CreateGameUseCase implements Operation<String, GameResult> {
    private final GameRepository repository;
    private final PositionDeserializer deserializer;
    private final GameIdGenerator idGenerator;

    public CreateGameUseCase(GameRepository repository, PositionDeserializer deserializer, GameIdGenerator idGenerator) {
        this.repository = repository;
        this.deserializer = deserializer;
        this.idGenerator = idGenerator;
    }

    public GameResult execute(String value) {
        if (value == null || value.isBlank()) {
            return GameResult.failure(GameError.INVALID_POSITION);
        }

        Position position;
        try {
            position = deserializer.deserialize(value);
        } catch (RuntimeException exception) {
            return GameResult.failure(GameError.INVALID_POSITION);
        }

        try {
            Game game = new Game(idGenerator.next(), position);
            repository.save(game);
            return GameResult.success(game);
        } catch (RuntimeException exception) {
            return GameResult.failure(GameError.INTERNAL_ERROR);
        }
    }
}
