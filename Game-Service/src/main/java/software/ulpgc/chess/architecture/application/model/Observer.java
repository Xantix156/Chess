package software.ulpgc.chess.architecture.application.model;


@FunctionalInterface
public interface Observer {
    void check(Position position, Move move);
}
