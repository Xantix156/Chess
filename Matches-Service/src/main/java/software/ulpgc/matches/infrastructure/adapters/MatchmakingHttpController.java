package software.ulpgc.matches.infrastructure.adapters;

import com.google.gson.*;
import io.javalin.http.Context;
import software.ulpgc.matches.architecture.application.model.MatchmakingResult;
import software.ulpgc.matches.architecture.application.usecases.*;

final class MatchmakingHttpController {
    private final FindMatchUseCase find;
    private final CancelMatchSearchUseCase cancel;
    private final MatchmakingJson json = new MatchmakingJson();
    private final MatchJson matches = new MatchJson(new Gson());

    MatchmakingHttpController(FindMatchUseCase find, CancelMatchSearchUseCase cancel) { this.find = find; this.cancel = cancel; }

    void search(Context context) {
        if (!context.isJson()) { error(context, 415, "UNSUPPORTED_MEDIA_TYPE", "Se requiere application/json"); return; }
        FindMatchUseCase.Input input;
        try { input = json.input(context.body()); }
        catch (JsonParseException exception) { error(context, 400, "INVALID_REQUEST", "Se requieren requestId y playerId de tipo texto"); return; }
        respond(context, find.execute(input));
    }

    private void respond(Context context, MatchmakingResult result) {
        if (result.succeeded()) {
            context.status(result.search().matched() ? 200 : 202).contentType("application/json").result(json.search(result.search()));
            return;
        }
        switch (result.error()) {
            case INVALID_INPUT -> error(context, 400, result.error().name(), "Se requiere un jugador y un identificador de busqueda");
            case PLAYER_NOT_FOUND -> error(context, 404, result.error().name(), "El perfil del jugador no existe");
            case SEARCH_CONFLICT -> error(context, 409, result.error().name(), "La busqueda pertenece a otro jugador");
        }
    }

    void cancel(Context context) {
        var match = cancel.execute(context.pathParam("requestId"));
        if (match.isPresent()) context.contentType("application/json").result(matches.match(match.get()));
        else context.status(204);
    }

    void unavailable(Context context) { error(context, 502, "SERVICE_UNAVAILABLE", "No se pudo conectar con Game Service o Players Service"); }

    private void error(Context context, int status, String code, String message) {
        context.status(status).contentType("application/json; charset=utf-8").result(matches.error(code, message));
    }
}
