package software.ulpgc.chess.infrastructure.adapters.persistence.pgn;

import software.ulpgc.chess.architecture.application.model.*;

final class PgnMoveText {
    private final SanNotation notation;

    PgnMoveText(SanNotation notation) { this.notation = notation; }

    String write(Game game, String result) {
        PgnLines text = new PgnLines();
        Position position = game.initialPosition();
        for (GameEvent event : game.history()) {
            text.add(number(position));
            text.add(notation.write(position, event.move(), event.position()));
            text.add(metadata(position, event));
            position = event.position();
        }
        text.add(result);
        return text.finish();
    }

    private String number(Position position) {
        State state = position.state();
        return state.fullmoveNumber() + (state.turn() == Color.White ? "." : "...");
    }

    private String metadata(Position before, GameEvent event) {
        Piece piece = before.board().pieceAt(event.move().from());
        boolean implicitPromotion = PgnSquares.promotes(piece, event.move().to()) && event.move().promotion() == null;
        return "{[%timestamp " + event.occurredAt() + "]" + (implicitPromotion ? " [%promotion default]" : "") + "}";
    }
}
