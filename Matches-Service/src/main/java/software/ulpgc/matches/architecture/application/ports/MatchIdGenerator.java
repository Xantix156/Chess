package software.ulpgc.matches.architecture.application.ports;

@FunctionalInterface
public interface MatchIdGenerator {
    String next();
}
