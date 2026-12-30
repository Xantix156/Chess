package software.ulpgc.chess.infrastructure.adapters;

import com.google.gson.Gson;
import software.ulpgc.chess.architecture.application.model.*;
import java.util.List;
import static software.ulpgc.chess.infrastructure.adapters.GameJsonView.coordinate;

public class GameJson {
    private final Gson gson;
    private final GameJsonView views = new GameJsonView();

    public GameJson(Gson gson) {
        this.gson = gson;
    }

    public String fen(String body) {
        CreateGameRequest request = gson.fromJson(body, CreateGameRequest.class);
        return request == null ? null : request.fen();
    }

    public Move move(String body) {
        MoveRequest request = gson.fromJson(body, MoveRequest.class);
        if (request == null || request.from() == null || request.to() == null) return null;
        Promotion promotion = request.promotion() == null ? null : Promotion.valueOf(request.promotion());
        return new Move(square(request.from()), square(request.to()), promotion);
    }

    public Square square(String value) {
        if (value == null || !value.matches("[a-hA-H][1-8]")) throw new IllegalArgumentException("Invalid coordinates");
        return Square.at(value);
    }

    public String created(Game game) {
        return gson.toJson(new CreatedGameResponse(game.id()));
    }

    public String legalMoves(Square from, List<Square> destinations) {
        return gson.toJson(new LegalMovesResponse(coordinate(from), destinations.stream().map(GameJsonView::coordinate).toList()));
    }

    public String game(Game game, GameOutcome outcome) {
        return gson.toJson(views.game(game, outcome));
    }

    public String history(Game game) {
        return gson.toJson(views.history(game));
    }

    public String error(String code, String message) {
        return gson.toJson(new ErrorResponse(code, message));
    }

    public String checkedMove(boolean legal, GameError error) {
        return gson.toJson(new CheckedMoveResponse(legal, error));
    }

    private record CreateGameRequest(String fen) {}
    private record MoveRequest(String from, String to, String promotion) {}
    private record CheckedMoveResponse(boolean legal, GameError error) {}
    private record LegalMovesResponse(String from, List<String> destinations) {}
    private record CreatedGameResponse(String id) {}
    private record ErrorResponse(String error, String message) {}
}
