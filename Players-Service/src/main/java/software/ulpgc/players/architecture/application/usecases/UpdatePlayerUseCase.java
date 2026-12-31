package software.ulpgc.players.architecture.application.usecases;

import software.ulpgc.players.architecture.application.Operation;
import software.ulpgc.players.architecture.application.domain.DuplicatePlayerNameException;
import software.ulpgc.players.architecture.application.model.*;
import software.ulpgc.players.architecture.application.ports.PlayerRepository;

public class UpdatePlayerUseCase implements Operation<UpdatePlayerUseCase.Input, PlayerResult> {
    public record Input(String id, String name) {}
    private final PlayerRepository repository;

    public UpdatePlayerUseCase(PlayerRepository repository) {
        this.repository = repository;
    }

    @Override
    public PlayerResult execute(Input input) {
        if (input == null || input.id() == null || input.id().isBlank()) {
            return PlayerResult.failure(PlayerError.PLAYER_NOT_FOUND);
        }
        PlayerName name;
        try {
            name = new PlayerName(input.name());
        } catch (IllegalArgumentException exception) {
            return PlayerResult.failure(PlayerError.INVALID_NAME);
        }
        return update(input.id(), name);
    }

    private PlayerResult update(String id, PlayerName name) {
        try {
            return repository.update(id, player -> player.withName(name)).map(PlayerResult::success)
                    .orElseGet(() -> PlayerResult.failure(PlayerError.PLAYER_NOT_FOUND));
        } catch (DuplicatePlayerNameException exception) {
            return PlayerResult.failure(PlayerError.NAME_ALREADY_EXISTS);
        } catch (RuntimeException exception) {
            return PlayerResult.failure(PlayerError.INTERNAL_ERROR);
        }
    }
}
