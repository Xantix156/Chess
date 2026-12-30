package software.ulpgc.players.architecture.application.usecases;

import software.ulpgc.players.architecture.application.Operation;
import software.ulpgc.players.architecture.application.model.*;
import software.ulpgc.players.architecture.application.ports.PlayerRepository;

public class GetPlayerUseCase implements Operation<String, PlayerResult> {
    private final PlayerRepository repository;

    public GetPlayerUseCase(PlayerRepository repository) {
        this.repository = repository;
    }

    @Override
    public PlayerResult execute(String id) {
        if (id == null || id.isBlank()) return PlayerResult.failure(PlayerError.PLAYER_NOT_FOUND);
        try {
            return repository.findById(id).map(PlayerResult::success)
                    .orElseGet(() -> PlayerResult.failure(PlayerError.PLAYER_NOT_FOUND));
        } catch (RuntimeException exception) {
            return PlayerResult.failure(PlayerError.INTERNAL_ERROR);
        }
    }
}
