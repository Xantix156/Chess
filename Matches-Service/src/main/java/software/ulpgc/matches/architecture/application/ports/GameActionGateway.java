package software.ulpgc.matches.architecture.application.ports;

import software.ulpgc.matches.architecture.application.model.*;

public interface GameActionGateway {
    MatchActionResult apply(String gameId, boolean white, MatchAction action);
}
