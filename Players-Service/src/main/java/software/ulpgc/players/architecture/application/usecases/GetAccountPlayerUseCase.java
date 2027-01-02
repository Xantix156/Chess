package software.ulpgc.players.architecture.application.usecases;

import software.ulpgc.players.architecture.application.model.PlayerError;
import software.ulpgc.players.architecture.application.model.PlayerResult;
import software.ulpgc.players.architecture.application.ports.AccountPlayerRepository;

public final class GetAccountPlayerUseCase {
    private final AccountPlayerRepository players;

    public GetAccountPlayerUseCase(AccountPlayerRepository players) { this.players = players; }

    public PlayerResult execute(String accountId) {
        if (accountId == null || accountId.isBlank()) return PlayerResult.failure(PlayerError.PLAYER_NOT_FOUND);
        return players.findByAccountId(accountId).map(PlayerResult::success)
                .orElseGet(() -> PlayerResult.failure(PlayerError.PLAYER_NOT_FOUND));
    }
}
