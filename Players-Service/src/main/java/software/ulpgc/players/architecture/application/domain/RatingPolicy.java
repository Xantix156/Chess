package software.ulpgc.players.architecture.application.domain;

import software.ulpgc.players.architecture.application.model.*;

public final class RatingPolicy {
    public RatingUpdate apply(Player winner, Player loser) {
        int points = winner.elo() < loser.elo() ? 100 : 50;
        return new RatingUpdate(winner.withElo(Math.addExact(winner.elo(), points)),
                loser.withElo(Math.max(0, loser.elo() - points)), points);
    }
}
