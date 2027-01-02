package software.ulpgc.players.infrastructure.adapters;

import com.google.gson.Gson;
import io.javalin.http.Context;
import software.ulpgc.players.architecture.application.usecases.GetAccountPlayerUseCase;

final class AccountPlayerHttpController {
    private final GetAccountPlayerUseCase get;
    private final PlayerHttpResponse response = new PlayerHttpResponse(new PlayerJson(new Gson()));

    AccountPlayerHttpController(GetAccountPlayerUseCase get) { this.get = get; }

    void get(Context context) { response.player(context, get.execute(context.pathParam("id")), 200); }
}
