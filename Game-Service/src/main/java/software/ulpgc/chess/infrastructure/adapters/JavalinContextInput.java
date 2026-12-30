package software.ulpgc.chess.infrastructure.adapters;

import io.javalin.http.Context;
import software.ulpgc.chess.architecture.application.model.Move;
import software.ulpgc.chess.architecture.application.model.Square;


public record JavalinContextInput(Context context, GameJson json) {
    public String id() { return context.pathParam("id"); }
    public String fen() { return json.fen(context.body()); }
    public Move move() { return json.move(context.body()); }
    public Square from() { return json.square(context.queryParam("from")); }
}
