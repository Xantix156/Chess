package software.ulpgc.chess.architecture.application.domain;

import software.ulpgc.chess.architecture.application.model.*;
import static software.ulpgc.chess.architecture.application.domain.Squares.opposite;

public final class GameAgreementRules {
    private final MoveRules moves;
    public GameAgreementRules(MoveRules moves) { this.moves = moves; }

    public Game apply(Game game, Color actor, GameAction action) {
        if (actor == null || action == null) throw new InvalidMoveException(GameError.INVALID_ACTION);
        if (repeated(game, actor, action)) return game;
        if (game.resolution() != null || moves.evaluate(game.position()).finished()) throw new InvalidMoveException(GameError.GAME_FINISHED);
        if (moves.evaluate(game.position()).status() == GameStatus.UNPLAYABLE) throw new InvalidMoveException(GameError.INVALID_ACTION);
        return switch (action) {
            case RESIGN -> game.withAgreement(new GameResolution(GameStatus.RESIGNED, opposite(actor)), null);
            case OFFER_DRAW -> offer(game, actor);
            case ACCEPT_DRAW, DECLINE_DRAW -> respond(game, actor, action);
        };
    }

    private Game offer(Game game, Color actor) {
        if (game.drawOffer() != null && game.drawOffer() != actor) throw new InvalidMoveException(GameError.DRAW_OFFER_PENDING);
        return game.withAgreement(null, actor);
    }

    private Game respond(Game game, Color actor, GameAction action) {
        if (game.drawOffer() == null) throw new InvalidMoveException(GameError.NO_DRAW_OFFER);
        if (game.drawOffer() == actor) throw new InvalidMoveException(GameError.OWN_DRAW_OFFER);
        return game.withAgreement(action == GameAction.ACCEPT_DRAW ? new GameResolution(GameStatus.DRAW_AGREED, null) : null, null);
    }

    private boolean repeated(Game game, Color actor, GameAction action) {
        return game.resolution() != null && (action == GameAction.RESIGN && game.resolution().status() == GameStatus.RESIGNED
                && game.resolution().winner() == opposite(actor) || action == GameAction.ACCEPT_DRAW && game.resolution().status() == GameStatus.DRAW_AGREED);
    }
}
