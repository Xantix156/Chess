package software.ulpgc.players.architecture.application.model;

public record RatingResult(RatingAward award, Error error) {
    public enum Error { INVALID_INPUT, PLAYER_NOT_FOUND, RESULT_CONFLICT }
    public static RatingResult success(RatingAward award) { return new RatingResult(award, null); }
    public static RatingResult failure(Error error) { return new RatingResult(null, error); }
}
