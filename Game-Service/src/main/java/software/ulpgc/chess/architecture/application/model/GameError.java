package software.ulpgc.chess.architecture.application.model;

public enum GameError {
    INVALID_POSITION,
    GAME_NOT_FOUND,
    INVALID_MOVE,
    WRONG_TURN,
    GAME_FINISHED,
    INVALID_ACTION,
    DRAW_OFFER_PENDING,
    NO_DRAW_OFFER,
    OWN_DRAW_OFFER,
    INTERNAL_ERROR
}
