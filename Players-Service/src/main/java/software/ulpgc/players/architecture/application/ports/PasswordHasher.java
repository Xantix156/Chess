package software.ulpgc.players.architecture.application.ports;

@FunctionalInterface
public interface PasswordHasher {
    String hash(String password);
}
