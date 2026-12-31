package software.ulpgc.players.architecture.application.domain;

public class DuplicatePlayerNameException extends RuntimeException {
    public DuplicatePlayerNameException() {
        super("A player already uses this name");
    }
}
