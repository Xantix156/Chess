package software.ulpgc.matches.infrastructure.adapters;

import io.javalin.http.Context;
import software.ulpgc.matches.architecture.application.usecases.CreateMatchUseCase;
import software.ulpgc.matches.architecture.application.usecases.GetMatchUseCase;

final class MatchHttpController {
    private final CreateMatchUseCase create;
    private final GetMatchUseCase get;
    private final MatchHttpRequest request;
    private final MatchHttpResponse response;

    MatchHttpController(CreateMatchUseCase create, GetMatchUseCase get, MatchJson json) {
        this.create = create;
        this.get = get;
        response = new MatchHttpResponse(json);
        request = new MatchHttpRequest(json, response);
    }

    void create(Context context) {
        request.input(context, input -> response.match(context, create.execute(input), 201));
    }

    void get(Context context) {
        response.match(context, get.execute(context.pathParam("id")), 200);
    }

    void httpFailure(Context context, int status) { response.httpFailure(context, status); }
}
