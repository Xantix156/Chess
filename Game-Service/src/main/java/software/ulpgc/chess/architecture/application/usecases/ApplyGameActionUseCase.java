package software.ulpgc.chess.architecture.application.usecases;

import software.ulpgc.chess.architecture.application.domain.*;
import software.ulpgc.chess.architecture.application.model.*;
import software.ulpgc.chess.architecture.application.ports.GameRepository;

public final class ApplyGameActionUseCase {
    private final GameRepository games;
    private final GameAgreementRules rules;

    public ApplyGameActionUseCase(GameRepository games, MoveRules moves) { this.games = games; rules = new GameAgreementRules(moves); }

    public GameResult execute(Input input) {
        if (input == null || input.id() == null || input.id().isBlank()) return GameResult.failure(GameError.GAME_NOT_FOUND);
        try {
            return games.update(input.id(), game -> rules.apply(game, input.actor(), input.action()))
                    .map(GameResult::success).orElseGet(() -> GameResult.failure(GameError.GAME_NOT_FOUND));
        } catch (InvalidMoveException exception) { return GameResult.failure(exception.error()); }
    }

    public record Input(String id, Color actor, GameAction action) {}
}
