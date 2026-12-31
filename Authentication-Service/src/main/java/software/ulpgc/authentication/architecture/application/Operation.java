package software.ulpgc.authentication.architecture.application;

@FunctionalInterface
public interface Operation<I, O> {
    O execute(I input);
}
