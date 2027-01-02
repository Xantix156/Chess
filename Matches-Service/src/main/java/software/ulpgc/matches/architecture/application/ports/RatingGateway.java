package software.ulpgc.matches.architecture.application.ports;

import software.ulpgc.matches.architecture.application.model.RatingChange;

public interface RatingGateway { RatingChange award(String matchId, String winnerId, String loserId); }
