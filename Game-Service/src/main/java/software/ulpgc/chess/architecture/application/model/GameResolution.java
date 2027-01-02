package software.ulpgc.chess.architecture.application.model;

public record GameResolution(GameStatus status, Color winner) {
    public GameResolution {
        if (status != GameStatus.RESIGNED && status != GameStatus.DRAW_AGREED
                || status == GameStatus.RESIGNED && winner == null || status == GameStatus.DRAW_AGREED && winner != null) {
            throw new IllegalArgumentException("Invalid game resolution");
        }
    }

    public GameOutcome outcome() { return new GameOutcome(status, winner, null); }
}
