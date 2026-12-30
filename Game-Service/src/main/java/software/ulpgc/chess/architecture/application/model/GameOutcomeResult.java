package software.ulpgc.chess.architecture.application.model;

public record GameOutcomeResult(GameOutcome outcome, GameError error) {
    public static GameOutcomeResult success(GameOutcome outcome) {
        return new GameOutcomeResult(outcome, null);
    }

    public static GameOutcomeResult failure(GameError error) {
        return new GameOutcomeResult(null, error);
    }

    public boolean succeeded() { return error == null; }
}
