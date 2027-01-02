package software.ulpgc.matches.architecture.application.ports;

import software.ulpgc.matches.architecture.application.model.MatchOutcome;

public interface GameOutcomeReader { MatchOutcome read(String gameId); }
