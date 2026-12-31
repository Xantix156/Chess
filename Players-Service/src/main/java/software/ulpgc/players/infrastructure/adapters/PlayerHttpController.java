package software.ulpgc.players.infrastructure.adapters;

import io.javalin.http.Context;
import software.ulpgc.players.architecture.application.Operation;
import software.ulpgc.players.architecture.application.model.PlayerError;
import software.ulpgc.players.architecture.application.model.PlayerResult;
import software.ulpgc.players.architecture.application.usecases.UpdatePlayerUseCase;

final class PlayerHttpController {
    private final Operation<String, PlayerResult> create;
    private final Operation<String, PlayerResult> get;
    private final Operation<String, PlayerResult> findByName;
    private final Operation<UpdatePlayerUseCase.Input, PlayerResult> update;
    private final PlayerHttpRequest request;
    private final PlayerHttpResponse response;

    PlayerHttpController(Operation<String, PlayerResult> create, Operation<String, PlayerResult> get,
                         Operation<UpdatePlayerUseCase.Input, PlayerResult> update,
                         Operation<String, PlayerResult> findByName, PlayerJson json) {
        this.create = create;
        this.get = get;
        this.update = update;
        this.findByName = findByName;
        response = new PlayerHttpResponse(json);
        request = new PlayerHttpRequest(json, response);
    }

    void create(Context context) {
        request.name(context, name -> response.player(context, create.execute(name), 201));
    }

    void get(Context context) {
        response.player(context, get.execute(context.pathParam("id")), 200);
    }

    void findByName(Context context) {
        response.player(context, findByName.execute(context.queryParam("name")), 200);
    }

    void update(Context context) {
        request.name(context, name -> response.player(context,
                update.execute(new UpdatePlayerUseCase.Input(context.pathParam("id"), name)), 200));
    }

    void internalError(Context context) {
        response.failure(context, PlayerError.INTERNAL_ERROR);
    }
}
