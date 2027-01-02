package software.ulpgc.matches.infrastructure.adapters;

import com.google.gson.*;
import software.ulpgc.matches.architecture.application.model.PlayerProfile;
import software.ulpgc.matches.architecture.application.ports.PlayerProfiles;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public final class HttpPlayerProfiles implements PlayerProfiles {
    private final ServiceHttpClient client;
    private final String baseUrl;

    public HttpPlayerProfiles(ServiceHttpClient client, URI service) {
        this.client = client; baseUrl = service.toString().replaceFirst("/+$", "") + "/players/";
    }

    @Override public PlayerProfile get(String id) {
        var response = client.get(URI.create(baseUrl + URLEncoder.encode(id, StandardCharsets.UTF_8).replace("+", "%20")));
        if (response.statusCode() != 200) throw new ServiceUnavailableException();
        try {
            var body = JsonParser.parseString(response.body()).getAsJsonObject();
            String name = body.get("name").getAsString();
            int elo = body.get("elo").getAsInt();
            if (!id.equals(RemoteJson.id(response.body())) || name.isBlank() || elo < 0) throw new ServiceUnavailableException();
            return new PlayerProfile(id, name, elo);
        } catch (JsonParseException | IllegalStateException | NullPointerException exception) { throw new ServiceUnavailableException(exception); }
    }
}
