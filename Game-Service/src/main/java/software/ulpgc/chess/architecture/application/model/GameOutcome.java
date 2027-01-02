package software.ulpgc.chess.architecture.application.model;

public record GameOutcome(GameStatus status, Color winner, Square checkedKing) {
    public boolean finished() {
        return status == GameStatus.CHECKMATE || status == GameStatus.STALEMATE
                || status == GameStatus.RESIGNED || status == GameStatus.DRAW_AGREED;
    }
}
