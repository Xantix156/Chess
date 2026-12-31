package software.ulpgc.authentication.architecture.application.ports;

@FunctionalInterface
public interface PasswordVerifier {
    boolean matches(String password, String passwordHash);
}
