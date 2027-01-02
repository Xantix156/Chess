package software.ulpgc.players.infrastructure.adapters;

import com.google.gson.Gson;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import software.ulpgc.players.architecture.application.model.Username;
import software.ulpgc.players.infrastructure.adapters.persistence.SqliteAccountRepository;
import software.ulpgc.players.support.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import static org.junit.jupiter.api.Assertions.*;
import static software.ulpgc.players.support.AccountFixtures.*;
import static software.ulpgc.players.support.AuthenticationHttpClient.*;

class RegistrationHttpTest {
    @TempDir Path directory;
    private Path database;
    private PlayerHttpServer server;
    private AuthenticationHttpClient client;

    @BeforeEach
    void start() {
        database = directory.resolve("players.db");
        server = AccountServerFixture.server(database).start("127.0.0.1", 0);
        client = new AuthenticationHttpClient(server.port());
    }

    @AfterEach
    void stop() { client.close(); server.close(); }

    @Test
    void registrationCreatesLinkedProfileAndCredentialsWithoutReturningPrivateFields() throws Exception {
        var created = client.post("/api/accounts/register", body(" Ana ", PASSWORD));
        assertEquals(201, created.statusCode(), created.body());
        var login = client.post("/api/accounts/login", body("Ana", PASSWORD));
        assertEquals(json(created), json(login));
        var stored = SqliteAccountRepository.open(database).findByUsername(new Username("Ana")).orElseThrow();
        assertTrue(new Argon2PasswordVerifier().matches(PASSWORD, stored.passwordHash()));
        assertFalse(created.body().contains(PASSWORD));
        assertFalse(created.body().contains(stored.passwordHash()));
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
             var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT p.id, p.name, p.elo FROM accounts a JOIN players p ON p.id = a.player_id")) {
            assertTrue(rows.next());
            assertEquals("Ana", rows.getString("name"));
            assertEquals(1000, rows.getInt("elo"));
            assertNotEquals(stored.identity().id(), rows.getString("id"));
            assertFalse(rows.next());
        }
    }

    @Test
    void accountProfileLookupUsesTheStableLinkAfterRenaming() throws Exception {
        var created = client.post("/api/accounts/register", body("Ana", PASSWORD));
        String accountId = json(created).get("id").getAsString();
        var profile = client.send("GET", "/api/accounts/" + accountId + "/player", null, "application/json");
        assertEquals(200, profile.statusCode());
        String playerId = json(profile).get("id").getAsString();
        assertNotEquals(accountId, playerId);
        assertEquals(200, client.send("PUT", "/players/" + playerId, "{\"name\":\"Nuevo nombre\"}", "application/json").statusCode());
        var renamed = client.send("GET", "/accounts/" + accountId + "/player", null, "application/json");
        assertEquals("Nuevo nombre", json(renamed).get("name").getAsString());
        assertEquals(playerId, json(renamed).get("id").getAsString());
        assertFalse(renamed.body().contains("password"));
    }

    @Test
    void aliasesShareUniquenessAndTheExistingPasswordRemainsValid() throws Exception {
        assertEquals(201, client.post("/registrations", body("Ana", PASSWORD)).statusCode());
        for (String path : new String[]{"/api/registrations", "/accounts/register", "/auth/accounts", "/api/auth/accounts"}) {
            assertError(client.post(path, body(" Ana ", "Otra frase de prueba")), 409, "USERNAME_ALREADY_EXISTS");
        }
        assertEquals(200, client.post("/auth/login", body("Ana", PASSWORD)).statusCode());
        assertError(client.post("/auth/login", body("Ana", "wrong password")), 401, "INVALID_CREDENTIALS");
    }

    @Test
    void twelveUnicodeCharactersAreAcceptedAndElevenAreRejected() throws Exception {
        assertError(client.post("/accounts/register", body("Ana", "😀".repeat(11))), 400, "INVALID_INPUT");
        assertEquals(201, client.post("/accounts/register", body("Ana", "😀".repeat(12))).statusCode());
        assertEquals(200, client.post("/accounts/login", body("Ana", "😀".repeat(12))).statusCode());
        assertError(client.post("/accounts/register", "{\"username\":\"Bob\",\"password\":42}"), 400, "INVALID_REQUEST");
    }

    @Test
    void concurrentRegistrationsCreateOnlyOneAccountAndProfile() throws Exception {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = executor.submit(() -> client.post("/accounts/register", body("Ana", PASSWORD)).statusCode());
            var second = executor.submit(() -> client.post("/api/registrations", body("Ana", PASSWORD)).statusCode());
            assertEquals(List.of(201, 409), java.util.stream.Stream.of(first.get(), second.get()).sorted().toList());
        }
        assertEquals(200, client.post("/api/accounts/login", body("Ana", PASSWORD)).statusCode());
    }

    @Test
    void corsAllowsTheFrontendAndRejectsAnUnconfiguredOrigin() throws Exception {
        try (var browser = HttpClient.newHttpClient()) {
            var uri = URI.create("http://127.0.0.1:" + server.port() + "/api/accounts/login");
            var request = HttpRequest.newBuilder(uri).header("Origin", "http://127.0.0.1:7070")
                    .header("Access-Control-Request-Method", "POST").header("Access-Control-Request-Headers", "content-type")
                    .method("OPTIONS", HttpRequest.BodyPublishers.noBody()).build();
            var response = browser.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(204, response.statusCode());
            assertEquals("http://127.0.0.1:7070", response.headers().firstValue("Access-Control-Allow-Origin").orElseThrow());
            var denied = HttpRequest.newBuilder(uri).header("Origin", "https://unconfigured.example")
                    .method("OPTIONS", HttpRequest.BodyPublishers.noBody()).build();
            response = browser.send(denied, HttpResponse.BodyHandlers.ofString());
            assertEquals(403, response.statusCode());
            assertTrue(response.headers().firstValue("Access-Control-Allow-Origin").isEmpty());
        }
    }

    private String body(String username, String password) {
        return new Gson().toJson(Map.of("username", username, "password", password));
    }
}
