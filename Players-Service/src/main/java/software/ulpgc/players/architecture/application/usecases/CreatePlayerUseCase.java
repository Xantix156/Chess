package software.ulpgc.players.architecture.application.usecases;

import software.ulpgc.players.architecture.application.Operation;
import software.ulpgc.players.architecture.application.domain.DuplicatePlayerNameException;
import software.ulpgc.players.architecture.application.model.*;
import software.ulpgc.players.architecture.application.ports.PlayerIdGenerator;
import software.ulpgc.players.architecture.application.ports.PlayerRepository;

public class CreatePlayerUseCase implements Operation<String, PlayerResult> {
    private final PlayerRepository repository;
    private final PlayerIdGenerator identifiers;

    public CreatePlayerUseCase(PlayerRepository repository, PlayerIdGenerator identifiers) {
        this.repository = repository;
        this.identifiers = identifiers;
    }

    @Override
    public PlayerResult execute(String value) {
        PlayerName name;
        try {
            name = new PlayerName(value);
        } catch (IllegalArgumentException exception) {
            return PlayerResult.failure(PlayerError.INVALID_NAME);
        }
        return create(name);
    }

    private PlayerResult create(PlayerName name) {
        try {
            Player player = new Player(identifiers.next(), name);
            repository.save(player);
            return PlayerResult.success(player);
        } catch (DuplicatePlayerNameException exception) {
            return PlayerResult.failure(PlayerError.NAME_ALREADY_EXISTS);
        } catch (RuntimeException exception) {
            return PlayerResult.failure(PlayerError.INTERNAL_ERROR);
        }
    }
}
