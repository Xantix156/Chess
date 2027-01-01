package software.ulpgc.authentication.infrastructure.adapters;

import io.javalin.http.Context;
import io.javalin.plugin.bundled.RateLimitPlugin;
import software.ulpgc.authentication.architecture.application.Operation;
import software.ulpgc.authentication.architecture.application.model.AuthenticationResult;
import software.ulpgc.authentication.architecture.application.usecases.LoginUseCase;
import java.util.concurrent.TimeUnit;

final class AuthenticationHttpController {
    private final Operation<LoginUseCase.Input, AuthenticationResult> login;
    private final AuthenticationHttpRequest request;
    private final AuthenticationHttpResponse response;

    AuthenticationHttpController(Operation<LoginUseCase.Input, AuthenticationResult> login, AuthenticationJson json) {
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
