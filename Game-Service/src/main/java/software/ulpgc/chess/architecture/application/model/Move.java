package software.ulpgc.chess.architecture.application.model;

public record Move(Square from, Square to, Promotion promotion) {
    public Move(Square from, Square to) {
        this(from, to, null);
    }
}
