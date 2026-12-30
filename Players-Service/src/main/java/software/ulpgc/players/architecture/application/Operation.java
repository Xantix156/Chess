package software.ulpgc.players.architecture.application;

@FunctionalInterface
public interface Operation<I, O> {
    O execute(I input);
}
