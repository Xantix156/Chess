package software.ulpgc.matches.infrastructure.adapters;

import com.google.gson.*;
import software.ulpgc.matches.architecture.application.model.MatchSearch;
import software.ulpgc.matches.architecture.application.usecases.FindMatchUseCase;

final class MatchmakingJson {
    private final Gson gson = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private final MatchJson matches = new MatchJson(gson);

    FindMatchUseCase.Input input(String body) {
        var object = gson.fromJson(body, JsonObject.class);
        if (object == null) throw new JsonParseException("Expected an object");
        return new FindMatchUseCase.Input(text(object, "requestId"), text(object, "playerId"));
    }

    String search(MatchSearch search) {
        var object = new JsonObject();
        object.addProperty("requestId", search.requestId());
        object.addProperty("playerId", search.playerId());
        object.addProperty("status", search.matched() ? "MATCHED" : "WAITING");
        object.addProperty("expiresAt", search.expiresAt().toString());
        if (search.matched()) object.add("match", JsonParser.parseString(matches.match(search.match())));
        return object.toString();
    }

    private String text(JsonObject object, String name) {
        var value = object.get(name);
        if (value == null || value.isJsonNull()) return null;
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) throw new JsonParseException("Expected text");
        return value.getAsString();
    }
}
