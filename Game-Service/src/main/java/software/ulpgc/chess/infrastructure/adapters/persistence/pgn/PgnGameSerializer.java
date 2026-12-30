package software.ulpgc.chess.infrastructure.adapters.persistence.pgn;

import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.architecture.application.domain.InvalidMoveException;
import software.ulpgc.chess.architecture.application.model.Game;
import software.ulpgc.chess.architecture.application.ports.GameSerializer;

public final class PgnGameSerializer implements GameSerializer {
    private final PgnTags tags = new PgnTags();
    private final PgnResult results;
    private final PgnMoveText moves;

    public PgnGameSerializer(MoveRules rules) {
        this.results = new PgnResult(rules);
        this.moves = new PgnMoveText(new SanNotation(rules));
    }

    @Override
    public String serialize(Game game) {
        try {
            return write(game);
        } catch (InvalidMoveException exception) {
            throw new IllegalArgumentException("The stored history contains an illegal move", exception);
        }
    }

    private String write(Game game) {
        String result = results.of(game.position());
        return tags.write(game, result) + moves.write(game, result);
    }
}
