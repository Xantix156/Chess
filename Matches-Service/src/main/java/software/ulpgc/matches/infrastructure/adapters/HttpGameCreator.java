package software.ulpgc.matches.infrastructure.adapters;

import com.google.gson.Gson;
import software.ulpgc.matches.architecture.application.ports.GameCreator;
import java.net.URI;
import java.util.Map;

public final class HttpGameCreator implements GameCreator {
    private static final String INITIAL_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
    private final ServiceHttpClient client;
    private final URI endpoint;

    public HttpGameCreator(ServiceHttpClient client, URI service) {
        this.client = client;
        endpoint = URI.create(service.toString().replaceFirst("/+$", "") + "/games");
    }

    @Override
    public String create() {
        var response = client.post(endpoint, new Gson().toJson(Map.of("fen", INITIAL_FEN)));
        if (response.statusCode() != 201) throw new ServiceUnavailableException();
        return RemoteJson.id(response.body());
    }
}
