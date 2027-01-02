package software.ulpgc.chess.infrastructure.adapters.persistence.pgn;

import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.architecture.application.model.*;
import java.util.Map;
import java.util.TreeMap;

final class PgnAgreement {
    Map<String, String> tags(Game game) {
        var tags = new TreeMap<String, String>();
        if (game.resolution() != null) tags.put("Ending", game.resolution().status().name());
        if (game.drawOffer() != null) tags.put("DrawOfferedBy", game.drawOffer().name());
        return tags;
    }

    Game read(Game game, PgnDocument document, MoveRules rules) {
        String ending = document.tags().get("Ending"), offer = document.tags().get("DrawOfferedBy");
        if (ending == null && offer == null) return game;
        var outcome = rules.evaluate(game.position());
        if (outcome.finished() || outcome.status() == GameStatus.UNPLAYABLE) throw new IllegalArgumentException("Invalid agreement metadata");
        var resolution = ending == null ? null : new GameResolution(GameStatus.valueOf(ending), winner(document.required("Result")));
        return game.withAgreement(resolution, offer == null ? null : Color.valueOf(offer));
    }

    private Color winner(String result) {
        return switch (result) { case "1-0" -> Color.White; case "0-1" -> Color.Black;
            case "1/2-1/2" -> null; default -> throw new IllegalArgumentException("An agreed ending needs a result"); };
    }
}
