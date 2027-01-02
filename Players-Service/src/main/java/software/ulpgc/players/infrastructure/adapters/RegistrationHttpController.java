package software.ulpgc.players.infrastructure.adapters;

import io.javalin.http.Context;
import io.javalin.plugin.bundled.RateLimitPlugin;
import software.ulpgc.players.architecture.application.model.AccountCreationResult;
import software.ulpgc.players.architecture.application.usecases.RegisterPlayerUseCase;
import java.util.concurrent.TimeUnit;

final class RegistrationHttpController {
    public record Input(String username, String password) {}

    private final RegisterPlayerUseCase register;
    private final AuthenticationJson json;
    private final AuthenticationHttpRequest request;
    private final AuthenticationHttpResponse response;

    RegistrationHttpController(RegisterPlayerUseCase register, AuthenticationJson json) {
        this.register = register;
        this.json = json;
        response = new AuthenticationHttpResponse(json);
        request = new AuthenticationHttpRequest(response);
    }

    void register(Context context) {
        context.with(RateLimitPlugin.class).requestPerTimeUnit(10, TimeUnit.MINUTES);
        request.credentials(context, json::registration, input -> respond(context,
                register.execute(new RegisterPlayerUseCase.Input(input.username(), input.password()))));
    }

    private void respond(Context context, AccountCreationResult result) {
        if (result.succeeded()) {
            context.status(201).contentType("application/json; charset=utf-8").result(json.identity(result.identity()));
            return;
        }
        switch (result.error()) {
            case INVALID_INPUT -> response.error(context, 400, result.error().name(), "Nombre de 1 a 50 caracteres y contrasena de 12 a 128");
            case USERNAME_ALREADY_EXISTS -> response.error(context, 409, result.error().name(), "El nombre de usuario ya esta registrado");
        }
    }
}
