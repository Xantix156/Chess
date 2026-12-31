package software.ulpgc.players.architecture.application.usecases;

import software.ulpgc.players.architecture.application.Operation;
import software.ulpgc.players.architecture.application.model.*;
import software.ulpgc.players.architecture.application.ports.PlayerRepository;

public class FindPlayerByNameUseCase implements Operation<String, PlayerResult> {
    private final PlayerRepository repository;

    public FindPlayerByNameUseCase(PlayerRepository repository) {
        this.repository = repository;
    }

    @Override
    public PlayerResult execute(String value) {
        PlayerName name;
        try {
            name = new PlayerName(value);
        } catch (IllegalArgumentException exception) {
            return PlayerResult.failure(PlayerError.INVALID_NAME);
        }
        return find(name);
    }

    private PlayerResult find(PlayerName name) {
        try {
            return repository.findByName(name).map(PlayerResult::success)
                    .orElseGet(() -> PlayerResult.failure(PlayerError.PLAYER_NOT_FOUND));
        } catch (RuntimeException exception) {
            return PlayerResult.failure(PlayerError.INTERNAL_ERROR);
        }
    }
}
