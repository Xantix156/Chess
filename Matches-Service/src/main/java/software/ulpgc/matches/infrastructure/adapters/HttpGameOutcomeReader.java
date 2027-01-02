package software.ulpgc.matches.infrastructure.adapters;

import com.google.gson.*;
import software.ulpgc.matches.architecture.application.model.MatchOutcome;
import software.ulpgc.matches.architecture.application.ports.GameOutcomeReader;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public final class HttpGameOutcomeReader implements GameOutcomeReader {
    private final ServiceHttpClient client;
    private final String baseUrl;

    public HttpGameOutcomeReader(ServiceHttpClient client, URI service) {
        this.client = client; baseUrl = service.toString().replaceFirst("/+$", "") + "/games/";
    }

    @Override public MatchOutcome read(String id) {
        var response = client.get(URI.create(baseUrl + URLEncoder.encode(id, StandardCharsets.UTF_8).replace("+", "%20")));
        if (response.statusCode() != 200) throw new ServiceUnavailableException();
        try {
            var body = JsonParser.parseString(response.body()).getAsJsonObject();
            if (!id.equals(RemoteJson.id(response.body()))) throw new ServiceUnavailableException();
            var outcome = body.getAsJsonObject("outcome");
            return switch (outcome.get("status").getAsString()) {
                case "CHECKMATE", "RESIGNED" -> winner(outcome.get("winner").getAsString());
                case "STALEMATE", "DRAW_AGREED" -> MatchOutcome.DRAW;
                case "IN_PROGRESS", "CHECK", "UNPLAYABLE" -> MatchOutcome.ONGOING;
                default -> throw new ServiceUnavailableException();
            };
        } catch (JsonParseException | IllegalStateException | NullPointerException exception) { throw new ServiceUnavailableException(exception); }
    }

    private MatchOutcome winner(String color) {
        return switch (color) { case "White" -> MatchOutcome.WHITE_WON; case "Black" -> MatchOutcome.BLACK_WON;
            default -> throw new ServiceUnavailableException(); };
    }
}
