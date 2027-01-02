package software.ulpgc.matches.infrastructure.adapters;

import com.google.gson.*;
import software.ulpgc.matches.architecture.application.model.RatingChange;
import software.ulpgc.matches.architecture.application.ports.RatingGateway;
import java.net.URI;

public final class HttpRatingGateway implements RatingGateway {
    private final ServiceHttpClient client;
    private final URI endpoint;
    private final Gson gson = new Gson();

    public HttpRatingGateway(ServiceHttpClient client, URI service) {
        this.client = client; endpoint = URI.create(service.toString().replaceFirst("/+$", "") + "/rating-results");
    }

    @Override public RatingChange award(String id, String winner, String loser) {
        var input = new AwardRequest(id, winner, loser);
        var response = client.post(endpoint, gson.toJson(input));
        if (response.statusCode() != 200) throw new ServiceUnavailableException();
        try {
            var result = gson.fromJson(response.body(), RatingChange.class);
            if (result == null || !id.equals(result.matchId()) || !winner.equals(result.winnerId()) || !loser.equals(result.loserId())
                    || (result.points() != 50 && result.points() != 100)) throw new ServiceUnavailableException();
            return result;
        } catch (JsonParseException exception) { throw new ServiceUnavailableException(exception); }
    }

    private record AwardRequest(String matchId, String winnerId, String loserId) {}
}
