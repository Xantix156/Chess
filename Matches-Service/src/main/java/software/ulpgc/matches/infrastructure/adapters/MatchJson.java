package software.ulpgc.matches.infrastructure.adapters;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import software.ulpgc.matches.architecture.application.model.Match;
import software.ulpgc.matches.architecture.application.model.MatchPlayers;
import software.ulpgc.matches.architecture.application.usecases.CreateMatchUseCase;

final class MatchJson {
    private final Gson gson;

    MatchJson(Gson gson) { this.gson = gson; }

    CreateMatchUseCase.Input input(String body) {
        JsonObject request = gson.fromJson(body, JsonObject.class);
        if (request == null) throw new JsonParseException("Expected a JSON object");
        return new CreateMatchUseCase.Input(text(request, "gameId"), text(request, "whitePlayerId"), text(request, "blackPlayerId"));
    }

    String match(Match match) {
        return gson.toJson(new MatchResponse(match.id(), match.gameId(), match.players(), match.createdAt().toString()));
    }

    String error(String code, String message) { return gson.toJson(new ErrorResponse(code, message)); }

    private String text(JsonObject request, String name) {
        var value = request.get(name);
        if (value == null || value.isJsonNull()) return null;
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) throw new JsonParseException("Expected a text field");
        return value.getAsString();
    }

    private record MatchResponse(String id, String gameId, MatchPlayers players, String createdAt) {}
    private record ErrorResponse(String error, String message) {}
}
