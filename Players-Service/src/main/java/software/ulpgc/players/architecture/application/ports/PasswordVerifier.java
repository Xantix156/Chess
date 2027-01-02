package software.ulpgc.players.architecture.application.ports;

@FunctionalInterface
public interface PasswordVerifier {
    boolean matches(String password, String passwordHash);
}
