package software.ulpgc.players.architecture.application.domain;

public class DuplicateUsernameException extends RuntimeException {
    public DuplicateUsernameException() {
        super("Username already exists");
    }
}
