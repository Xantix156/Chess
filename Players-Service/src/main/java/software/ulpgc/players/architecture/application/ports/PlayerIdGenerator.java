package software.ulpgc.players.architecture.application.ports;

@FunctionalInterface
public interface PlayerIdGenerator {
    String next();
}
