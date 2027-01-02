package software.ulpgc.matches.architecture.application.model;

public record MatchActionResult(Error error) {
    public enum Error { INVALID_INPUT, INVALID_ACTION, MATCH_NOT_FOUND, NOT_PARTICIPANT, GAME_FINISHED,
        DRAW_OFFER_PENDING, NO_DRAW_OFFER, OWN_DRAW_OFFER }
    public static MatchActionResult success() { return new MatchActionResult(null); }
    public static MatchActionResult failure(Error error) { return new MatchActionResult(error); }
}
