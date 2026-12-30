package software.ulpgc.chess.architecture.application;


@FunctionalInterface
public interface Operation<I, O> {
    O execute(I input);
}
