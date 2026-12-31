package software.ulpgc.players.infrastructure.adapters;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import software.ulpgc.players.architecture.application.model.Player;

final class PlayerJson {
    private final Gson gson;

    PlayerJson(Gson gson) {
        this.gson = gson;
    }

    String name(String body) {
        JsonObject request = gson.fromJson(body, JsonObject.class);
        if (request == null || !request.has("name") || request.get("name").isJsonNull()) return null;
        var name = request.get("name");
        if (!name.isJsonPrimitive() || !name.getAsJsonPrimitive().isString()) {
            throw new JsonParseException("The name must be a string");
        }
        return name.getAsString();
    }

    String player(Player player) {
        return gson.toJson(new PlayerResponse(player.id(), player.name().value(), player.createdAt().toString(), player.elo()));
    }

    String error(String code, String message) {
        return gson.toJson(new ErrorResponse(code, message));
    }

    private record PlayerResponse(String id, String name, String createdAt, int elo) {}
    private record ErrorResponse(String error, String message) {}
}
