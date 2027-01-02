package software.ulpgc.matches.infrastructure.adapters;

import com.google.gson.Gson;
import io.javalin.config.JavalinConfig;
import io.javalin.http.Context;
import software.ulpgc.matches.architecture.application.model.*;
import software.ulpgc.matches.architecture.application.usecases.SearchMatchArchiveUseCase;
import java.util.*;

public final class MatchArchiveHttpRoutes {
    private final SearchMatchArchiveUseCase search;
    private final Gson gson = new Gson();

    public MatchArchiveHttpRoutes(SearchMatchArchiveUseCase search) { this.search = search; }

    void configure(JavalinConfig config) {
        for (String prefix : new String[]{"", "/api"}) config.routes.get(prefix + "/matches/finished", this::find);
    }

    private void find(Context context) {
        int page;
        try { page = Integer.parseInt(Optional.ofNullable(context.queryParam("page")).orElse("1")); }
        catch (NumberFormatException exception) { invalid(context); return; }
        var result = search.execute(new SearchMatchArchiveUseCase.Input(context.queryParam("name"), context.queryParam("date"), page));
        if (result.error() != null) { invalid(context); return; }
        var value = result.page();
        context.contentType("application/json").result(gson.toJson(new PageResponse(value.matches().stream().map(this::entry).toList(),
                value.total(), value.page(), ArchivePage.SIZE, value.incomplete())));
    }

    private EntryResponse entry(ArchivedMatch value) {
        var match = value.match();
        String result = switch (value.outcome()) { case WHITE_WON -> "1-0"; case BLACK_WON -> "0-1"; case DRAW -> "½-½";
            default -> throw new IllegalStateException("Unfinished archive entry"); };
        return new EntryResponse(match.id(), match.gameId(), match.createdAt().toString(), value.participants().white(), value.participants().black(), result);
    }

    private void invalid(Context context) {
        context.status(400).contentType("application/json").result(gson.toJson(Map.of("error", "INVALID_FILTER", "message", "Revisa el nombre, la fecha y la página de búsqueda.")));
    }

    private record EntryResponse(String id, String gameId, String createdAt, PlayerProfile white, PlayerProfile black, String result) {}
    private record PageResponse(List<EntryResponse> matches, long total, int page, int pageSize, boolean incomplete) {}
}
