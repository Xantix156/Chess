package software.ulpgc.matches.infrastructure.adapters;

import com.google.gson.*;
import software.ulpgc.matches.architecture.application.model.*;
import software.ulpgc.matches.architecture.application.ports.GameActionGateway;
import java.net.*;
import java.nio.charset.StandardCharsets;

public final class HttpGameActionGateway implements GameActionGateway {
    private final ServiceHttpClient client;
    private final String baseUrl;
    private final Gson gson = new Gson();

    public HttpGameActionGateway(ServiceHttpClient client, URI service) {
        this.client = client; baseUrl = service.toString().replaceFirst("/+$", "") + "/games/";
    }

    @Override public MatchActionResult apply(String id, boolean white, MatchAction action) {
        var uri = URI.create(baseUrl + URLEncoder.encode(id, StandardCharsets.UTF_8).replace("+", "%20") + "/actions");
        var response = client.post(uri, gson.toJson(new ActionRequest(white ? "White" : "Black", action.name())));
        if (response.statusCode() == 200) {
            if (!id.equals(RemoteJson.id(response.body()))) throw new ServiceUnavailableException();
            return MatchActionResult.success();
        }
        if (response.statusCode() != 400 && response.statusCode() != 409) throw new ServiceUnavailableException();
        try {
            var error = JsonParser.parseString(response.body()).getAsJsonObject().get("error").getAsString();
            return MatchActionResult.failure(MatchActionResult.Error.valueOf(error));
        } catch (JsonParseException | IllegalArgumentException | IllegalStateException | NullPointerException exception) {
            throw new ServiceUnavailableException(exception);
        }
    }

    private record ActionRequest(String actor, String action) {}
}
