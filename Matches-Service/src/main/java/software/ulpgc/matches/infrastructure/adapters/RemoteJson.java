package software.ulpgc.matches.infrastructure.adapters;

import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

final class RemoteJson {
    static String id(String body) {
        try {
            var value = JsonParser.parseString(body).getAsJsonObject().get("id");
            if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString() || value.getAsString().isBlank()) {
                throw new ServiceUnavailableException();
            }
            return value.getAsString();
        } catch (JsonParseException | IllegalStateException exception) { throw new ServiceUnavailableException(exception); }
    }
}
