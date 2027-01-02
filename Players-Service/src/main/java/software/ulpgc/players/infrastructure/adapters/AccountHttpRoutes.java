package software.ulpgc.players.infrastructure.adapters;

import com.google.gson.GsonBuilder;
import com.google.gson.Strictness;
import io.javalin.config.JavalinConfig;
import io.javalin.http.Handler;
import io.javalin.http.HttpResponseException;
import io.javalin.plugin.bundled.RateLimitPlugin;
import software.ulpgc.players.architecture.application.usecases.*;
import java.util.List;

public final class AccountHttpRoutes {
    private final AuthenticationHttpController login;
    private final RegistrationHttpController register;
    private final AccountCors cors;
    private final AccountPlayerHttpController player;

    public AccountHttpRoutes(LoginUseCase login, RegisterPlayerUseCase register, GetAccountPlayerUseCase player, List<String> origins) {
        var json = new AuthenticationJson(new GsonBuilder().setStrictness(Strictness.STRICT).create());
        this.login = new AuthenticationHttpController(login, json);
        this.register = new RegistrationHttpController(register, json);
        cors = new AccountCors(origins);
        this.player = new AccountPlayerHttpController(player);
    }

    void configure(JavalinConfig config) {
        config.http.maxRequestSize = 8192;
        config.http.prefer405over404 = true;
        config.registerPlugin(new RateLimitPlugin(rate -> rate.setKeyFunction(context ->
                context.req().getRemoteAddr() + (context.path().endsWith("/login") ? "/login" : "/register"))));
        config.routes.before(context -> context.header("Cache-Control", "no-store").header("X-Content-Type-Options", "nosniff"));
        cors.configure(config);
        for (String prefix : new String[]{"", "/api"}) {
            config.routes.get(prefix + "/accounts/{id}/player", player::get);
            route(config, prefix + "/accounts/login", login::login);
            route(config, prefix + "/auth/login", login::login);
            route(config, prefix + "/accounts/register", register::register);
            route(config, prefix + "/registrations", register::register);
            route(config, prefix + "/auth/accounts", register::register);
        }
        config.routes.exception(HttpResponseException.class, (exception, context) -> login.httpFailure(context, exception.getStatus()));
        config.routes.error(404, context -> login.httpFailure(context, 404));
        config.routes.error(405, context -> login.httpFailure(context, 405));
    }

    private void route(JavalinConfig config, String path, Handler handler) {
        config.routes.post(path, handler);
        config.routes.options(path, cors::preflight);
    }
}
