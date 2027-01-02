package software.ulpgc.matches.infrastructure.adapters.persistence;

import software.ulpgc.matches.architecture.application.domain.ArchiveNames;
import software.ulpgc.matches.architecture.application.model.*;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;

final class ArchiveSql {
    private static final String FROM = " FROM matches m JOIN match_archive a ON a.match_id = m.id ";
    private static final String FILTER = " WHERE (? = '' OR a.white_search LIKE ? ESCAPE '!' OR a.black_search LIKE ? ESCAPE '!') AND (? IS NULL OR date(m.created_at) = ?) ";
    private final ArchiveRows rows = new ArchiveRows();

    void insert(Connection connection, ArchivedMatch entry) throws SQLException {
        try (var statement = connection.prepareStatement("INSERT INTO match_archive VALUES (?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT(match_id) DO NOTHING")) {
            var white = entry.participants().white(); var black = entry.participants().black();
            statement.setString(1, entry.match().id()); statement.setString(2, white.name()); statement.setString(3, black.name());
            statement.setInt(4, white.elo()); statement.setInt(5, black.elo());
            statement.setString(6, ArchiveNames.normalize(white.name())); statement.setString(7, ArchiveNames.normalize(black.name()));
            statement.setString(8, entry.outcome().name()); statement.executeUpdate();
        }
    }

    List<Match> pending(Connection connection, LocalDate date) throws SQLException {
        String sql = "SELECT m.* FROM matches m LEFT JOIN match_archive a ON a.match_id = m.id WHERE a.match_id IS NULL AND (? IS NULL OR date(m.created_at) = ?) ORDER BY m.id";
        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, date == null ? null : date.toString()); statement.setString(2, date == null ? null : date.toString());
            var result = new ArrayList<Match>();
            try (var values = statement.executeQuery()) { while (values.next()) result.add(rows.match(values)); }
            return List.copyOf(result);
        }
    }

    ArchivePage search(Connection connection, ArchiveFilter filter) throws SQLException {
        long total;
        try (var statement = connection.prepareStatement("SELECT count(*)" + FROM + FILTER)) {
            bind(statement, filter);
            try (var values = statement.executeQuery()) { values.next(); total = values.getLong(1); }
        }
        String sql = "SELECT m.*, a.*" + FROM + FILTER + " ORDER BY julianday(m.created_at) DESC, m.id DESC LIMIT ? OFFSET ?";
        try (var statement = connection.prepareStatement(sql)) {
            bind(statement, filter); statement.setInt(6, ArchivePage.SIZE); statement.setLong(7, filter.offset());
            var result = new ArrayList<ArchivedMatch>();
            try (var values = statement.executeQuery()) { while (values.next()) result.add(rows.entry(values)); }
            return new ArchivePage(result, total, filter.page(), false);
        }
    }

    private void bind(PreparedStatement statement, ArchiveFilter filter) throws SQLException {
        String name = ArchiveNames.normalize(filter.name());
        String pattern = "%" + name.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        statement.setString(1, name); statement.setString(2, pattern); statement.setString(3, pattern);
        statement.setString(4, filter.date() == null ? null : filter.date().toString());
        statement.setString(5, filter.date() == null ? null : filter.date().toString());
    }
}
