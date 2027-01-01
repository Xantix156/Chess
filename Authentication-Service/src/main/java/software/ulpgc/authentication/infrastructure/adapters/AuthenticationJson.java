package software.ulpgc.authentication.infrastructure.adapters;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import software.ulpgc.authentication.architecture.application.model.Identity;
import software.ulpgc.authentication.architecture.application.usecases.LoginUseCase;

final class AuthenticationJson {
    private final Gson gson;

    AuthenticationJson(Gson gson) {
        this.gson = gson;
    }

    LoginUseCase.Input credentials(String body) {
        JsonObject request = gson.fromJson(body, JsonObject.class);
        if (request == null) throw new JsonParseException("Expected a JSON object");
        return new LoginUseCase.Input(text(request, "username"), text(request, "password"));
    }

    String identity(Identity identity) {
        return gson.toJson(new IdentityResponse(identity.id(), identity.username().value()));
    }

    String error(String code, String message) {
        return gson.toJson(new ErrorResponse(code, message));
    }

    private String text(JsonObject request, String name) {
        var value = request.get(name);
        if (value == null || value.isJsonNull()) return null;
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new JsonParseException("Expected a text field");
        }
        return value.getAsString();
    }

    private record IdentityResponse(String id, String username) {}
    private record ErrorResponse(String error, String message) {}
}
