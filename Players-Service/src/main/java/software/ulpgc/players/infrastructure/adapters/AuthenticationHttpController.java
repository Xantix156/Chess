package software.ulpgc.players.infrastructure.adapters;

import io.javalin.http.Context;
import io.javalin.plugin.bundled.RateLimitPlugin;
import software.ulpgc.players.architecture.application.usecases.LoginUseCase;
import java.util.concurrent.TimeUnit;

final class AuthenticationHttpController {
    private final LoginUseCase login;
    private final AuthenticationHttpRequest request;
    private final AuthenticationHttpResponse response;

    AuthenticationHttpController(LoginUseCase login, AuthenticationJson json) {
        this.login = login;
        response = new AuthenticationHttpResponse(json);
        request = new AuthenticationHttpRequest(json, response);
    }

    void login(Context context) {
        context.with(RateLimitPlugin.class).requestPerTimeUnit(10, TimeUnit.MINUTES);
        request.credentials(context, input -> response.authentication(context, login.execute(input)));
    }

    void httpFailure(Context context, int status) {
        response.httpFailure(context, status);
    }
}
