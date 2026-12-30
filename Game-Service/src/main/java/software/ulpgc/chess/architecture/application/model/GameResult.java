package software.ulpgc.chess.architecture.application.model;

public record GameResult(Game game, GameError error) {
    public static GameResult success(Game game) {
        return new GameResult(game, null);
    }

    public static GameResult failure(GameError error) {
        return new GameResult(null, error);
    }

    public boolean succeeded() {
        return error == null;
    }
}
