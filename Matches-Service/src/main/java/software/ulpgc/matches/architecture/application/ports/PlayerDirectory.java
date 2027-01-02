package software.ulpgc.matches.architecture.application.ports;

@FunctionalInterface
public interface PlayerDirectory { boolean exists(String playerId); }
