package software.ulpgc.matches.infrastructure.adapters;

import software.ulpgc.matches.architecture.application.ports.PlayerDirectory;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public final class HttpPlayerDirectory implements PlayerDirectory {
    private final ServiceHttpClient client;
    private final String baseUrl;

    public HttpPlayerDirectory(ServiceHttpClient client, URI service) {
        this.client = client;
        baseUrl = service.toString().replaceFirst("/+$", "") + "/players/";
    }

    @Override
    public boolean exists(String playerId) {
        var response = client.get(URI.create(baseUrl + URLEncoder.encode(playerId, StandardCharsets.UTF_8).replace("+", "%20")));
        if (response.statusCode() == 404) return false;
        if (response.statusCode() != 200) throw new ServiceUnavailableException();
        return playerId.equals(RemoteJson.id(response.body()));
    }
}
