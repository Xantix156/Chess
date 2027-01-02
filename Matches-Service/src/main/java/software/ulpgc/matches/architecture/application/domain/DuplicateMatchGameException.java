package software.ulpgc.matches.architecture.application.domain;

public final class DuplicateMatchGameException extends RuntimeException {
    public DuplicateMatchGameException() {
        super("The game already belongs to a match");
    }
}
