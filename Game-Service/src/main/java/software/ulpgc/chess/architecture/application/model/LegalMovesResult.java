package software.ulpgc.chess.architecture.application.model;

import java.util.List;

public record LegalMovesResult(List<Square> destinations, GameError error) {
    public static LegalMovesResult success(List<Square> destinations) {
        return new LegalMovesResult(List.copyOf(destinations), null);
    }

    public static LegalMovesResult failure(GameError error) {
        return new LegalMovesResult(List.of(), error);
    }

    public boolean succeeded() {
        return error == null;
    }
}
