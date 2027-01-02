package software.ulpgc.players.infrastructure.adapters;

import com.google.gson.Gson;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import software.ulpgc.players.architecture.application.model.Account;
import software.ulpgc.players.architecture.application.usecases.LoginUseCase;
import software.ulpgc.players.infrastructure.adapters.persistence.SqliteAccountRepository;
import software.ulpgc.players.support.AuthenticationHttpClient;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;
import static software.ulpgc.players.support.AccountFixtures.*;
import static software.ulpgc.players.support.AuthenticationHttpClient.*;

class AuthenticationHttpServerTest {
    @TempDir Path directory;
    private Path database;
    private PlayerHttpServer server;
    private AuthenticationHttpClient client;

    @BeforeEach
    void start() throws Exception {
        database = directory.resolve("authentication.db");
        var accounts = SqliteAccountRepository.open(database);
        insert(database, ANA);
        server = software.ulpgc.players.support.AccountServerFixture.server(database).start("127.0.0.1", 0);
        client = new AuthenticationHttpClient(server.port());
    }

    @AfterEach
    void stop() {
        if (client != null) client.close();
        if (server != null) server.close();
    }

    @Test
    void bothPrefixesAuthenticateAndReturnOnlyTheIdentity() throws Exception {
        String body = new Gson().toJson(Map.of("username", " Ana ", "password", PASSWORD));
        for (String path : new String[]{"/auth/login", "/api/auth/login"}) {
            var response = client.post(path, body);
            assertEquals(200, response.statusCode(), response.body());
            assertEquals(Set.of("id", "username"), json(response).keySet());
            assertEquals(ANA.identity().id(), json(response).get("id").getAsString());
            assertEquals("Ana", json(response).get("username").getAsString());
            assertEquals("no-store", response.headers().firstValue("Cache-Control").orElseThrow());
            assertEquals("nosniff", response.headers().firstValue("X-Content-Type-Options").orElseThrow());
            assertTrue(response.headers().firstValue("Set-Cookie").isEmpty());
            assertFalse(response.body().contains(HASH));
            assertFalse(response.body().contains(PASSWORD));
        }
    }

    @Test
    void missingAccountsAndIncorrectPasswordsHaveIdenticalResponses() throws Exception {
        var missing = client.post("/auth/login", "{\"username\":\"Luis\",\"password\":\"incorrect password\"}");
        var incorrect = client.post("/auth/login", "{\"username\":\"Ana\",\"password\":\"incorrect password\"}");
        assertError(missing, 401, "INVALID_CREDENTIALS");
        assertError(incorrect, 401, "INVALID_CREDENTIALS");
        assertEquals(missing.body(), incorrect.body());
        assertError(client.post("/auth/login", "{\"username\":\"ana\",\"password\":\"incorrect password\"}"), 401, "INVALID_CREDENTIALS");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"username\":\"Ana\"}", "{\"password\":\"example\"}",
            "{\"username\":null,\"password\":\"example\"}", "{\"username\":\"Ana\",\"password\":null}",
            "{\"username\":\" \" ,\"password\":\"example\"}", "{\"username\":\"Ana\",\"password\":\"\"}",
            "{\"username\":\"Ana\\n\",\"password\":\"example\"}"})
    void rejectsInvalidCredentialsBeforeVerification(String body) throws Exception {
        assertError(client.post("/auth/login", body), 400, "INVALID_INPUT");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{", "null", "[]", "true", "\"Ana\"", "{'username':'Ana'}",
            "{\"username\":42,\"password\":\"example\"}", "{\"username\":\"Ana\",\"password\":true}",
            "{\"username\":{},\"password\":[]}", "{} trailing"})
    void rejectsMalformedJsonAndIncorrectTypes(String body) throws Exception {
        assertError(client.post("/api/auth/login", body), 400, "INVALID_REQUEST");
    }

    @Test
    void rejectsUnsupportedContentTypesAndLargeRequests() throws Exception {
        String body = "{\"username\":\"Ana\",\"password\":\"example\"}";
        assertError(client.send("POST", "/auth/login", body, "text/plain"), 415, "UNSUPPORTED_MEDIA_TYPE");
        assertError(client.send("POST", "/auth/login", body, "application/x-www-form-urlencoded"), 415, "UNSUPPORTED_MEDIA_TYPE");
        assertError(client.post("/auth/login", "{\"username\":\"Ana\",\"password\":\"" + "x".repeat(9000) + "\"}"), 413, "REQUEST_TOO_LARGE");
    }

    @Test
    void onlyPostCanLogInAndTheServiceDoesNotRegisterAccounts() throws Exception {
        assertError(client.send("GET", "/auth/login", null, "application/json"), 405, "METHOD_NOT_ALLOWED");
        assertError(client.send("PUT", "/api/auth/login", "{}", "application/json"), 405, "METHOD_NOT_ALLOWED");
        assertError(client.post("/auth/register", "{}"), 404, "NOT_FOUND");
    }

    @Test
    void limitsAttemptsAcrossAliasesUsingTheConnectionAddress() throws Exception {
        for (int i = 0; i < 10; i++) {
            String path = i % 2 == 0 ? "/auth/login" : "/api/auth/login";
            assertError(client.post(path, "{\"username\":\"Ana\",\"password\":\"incorrect\"}"), 401, "INVALID_CREDENTIALS");
        }
        var response = client.post("/auth/login", "{\"username\":\"Luis\",\"password\":\"incorrect\"}");
        assertError(response, 429, "TOO_MANY_REQUESTS");
        assertEquals("60", response.headers().firstValue("Retry-After").orElseThrow());
    }

    @Test
    void storageAndHashFailuresUseJavalinsDefaultServerError() throws Exception {
        execute(database, "DELETE FROM accounts");
        String damaged = "$argon2id$private-damaged-hash";
        insert(database, new Account(ANA.identity(), damaged));
        var hashFailure = client.post("/auth/login", "{\"username\":\"Ana\",\"password\":\"private-password\"}");
        assertEquals(500, hashFailure.statusCode());
        assertFalse(hashFailure.body().contains(damaged));
        assertFalse(hashFailure.body().contains("private-password"));
        execute(database, "DROP TABLE accounts");
        assertEquals(500, client.post("/auth/login", "{\"username\":\"Ana\",\"password\":\"example\"}").statusCode());
    }

    @Test
    void unexpectedRepositoryFailuresDoNotExposeTheirDetails() throws Exception {
        var login = new LoginUseCase(username -> {
            throw new IllegalStateException("private failure with credentials");
        }, (password, hash) -> false);
        try (var broken = software.ulpgc.players.support.AccountServerFixture.server(database, login)
                .start("127.0.0.1", 0); var otherClient = new AuthenticationHttpClient(broken.port())) {
            var response = otherClient.post("/auth/login", "{\"username\":\"Ana\",\"password\":\"example\"}");
            assertEquals(500, response.statusCode());
            assertFalse(response.body().contains("private failure"));
        }
    }
}
