package software.ulpgc.players.architecture.application.ports;

@FunctionalInterface
public interface AccountIdGenerator {
    String next();
}
