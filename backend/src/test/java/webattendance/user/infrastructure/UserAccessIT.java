package webattendance.user.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.MethodOrderer.OrderAnnotation;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Ejecutar contra una base PostgreSQL nueva y descartable. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestMethodOrder(OrderAnnotation.class)
class UserAccessIT {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 1);
    private static final String ADMIN_USERNAME = "operador-inicial";
    private static final String ADMIN_PASSWORD = testPassword();
    private static final String ADMIN = basic(ADMIN_USERNAME, ADMIN_PASSWORD);
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final JsonMapper json = JsonMapper.builder().build();
    private final int port;
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwords;

    @Autowired
    UserAccessIT(@LocalServerPort int port, JdbcTemplate jdbc, PasswordEncoder passwords) {
        this.port = port;
        this.jdbc = jdbc;
        this.passwords = passwords;
    }

    @DynamicPropertySource
    static void provisioning(DynamicPropertyRegistry registry) {
        registry.add("ATTENDANCE_ADMIN_USERNAME", () -> ADMIN_USERNAME);
        registry.add("ATTENDANCE_ADMIN_PASSWORD", () -> ADMIN_PASSWORD);
        registry.add("ATTENDANCE_ADMIN_PASSWORD_HASH", () -> "");
    }

    @Test
    @Order(1)
    void createsAccountsWithIndependentRolesAndUniqueNamesAndLinks() throws Exception {
        assertEquals("ADMINISTRATOR", get("/session", ADMIN).get("role").asString());
        assertCode(401, "POST", "/users", Map.of(), null);
        assertCode(401, "GET", "/session", null, basic("cuenta-ausente", testPassword()));
        String employee = worker("Ana");
        String workerPassword = testPassword();
        var roster = user("Ana.Vista", workerPassword, "WORKER", employee);
        var person = get("/session", basic("ANA.VISTA", workerPassword));
        assertEquals("ana.vista", person.get("username").asString());
        assertEquals("WORKER", person.get("role").asString());
        assertEquals(employee, person.get("workerId").asString());
        assertEquals(roster.get("id"), person.get("id"));
        assertEquals("ADMINISTRATIVE", get("/me", basic("ana.vista", workerPassword)).get("type").asString());

        String hrPassword = testPassword();
        var hr = user("consulta-rrhh", hrPassword, "HUMAN_RESOURCES", null);
        var hrSession = get("/session", basic("consulta-rrhh", hrPassword));
        assertEquals(hr.get("id"), hrSession.get("id"));
        assertEquals("HUMAN_RESOURCES", hrSession.get("role").asString());
        assertTrue(hrSession.get("workerId").isNull());
        assertEquals(roster, get("/users/" + roster.get("id").asString(), ADMIN));
        assertTrue(get("/users", ADMIN).valueStream().anyMatch(roster::equals));
        assertFalse(roster.has("password"));
        assertFalse(roster.has("passwordHash"));

        assertCode(401, "GET", "/session", null, basic("ana.vista", testPassword()));
        assertCode(409, "POST", "/users", Map.of("username", "ANA.VISTA", "password", testPassword(),
                "role", "HUMAN_RESOURCES"), ADMIN);
        assertCode(409, "POST", "/users", Map.of("username", "vinculo-repetido", "password", testPassword(),
                "role", "HUMAN_RESOURCES", "workerId", employee), ADMIN);
        assertCode(400, "POST", "/users", Map.of("username", "falta-ficha", "password", testPassword(),
                "role", "WORKER"), ADMIN);
        assertCode(404, "POST", "/users", Map.of("username", "ficha-ausente", "password", testPassword(),
                "role", "WORKER", "workerId", UUID.randomUUID().toString()), ADMIN);
        assertCode(400, "POST", "/users", Map.of("username", "clave-debil", "password", "todasletras",
                "role", "HUMAN_RESOURCES"), ADMIN);
    }

    @Test
    @Order(2)
    void restrictsPersonalReadsToTheAuthenticatedLinkAndHrToGeneralReadOnly() throws Exception {
        String own = worker("Luis");
        String foreign = worker("Rosa");
        String workerPassword = testPassword();
        String hrPassword = testPassword();
        user("personal-luis", workerPassword, "WORKER", own);
        user("reporte-rrhh", hrPassword, "HUMAN_RESOURCES", null);
        String viewer = basic("personal-luis", workerPassword);
        String hr = basic("reporte-rrhh", hrPassword);
        String ownAttendance = mark(own);
        String foreignAttendance = mark(foreign);
        var corrected = correct(ownAttendance, "08:10", ADMIN);

        assertEquals(own, get("/me?workerId=" + foreign, viewer).get("id").asString());
        assertEquals(own, get("/me/schedule", viewer).get("workerId").asString());
        var history = get("/me/attendance?from=" + DAY + "&to=" + DAY + "&workerId=" + foreign, viewer);
        assertEquals(List.of(ownAttendance), history.valueStream().map(row -> row.get("id").asString()).toList());
        var personal = get("/me/attendance/" + ownAttendance, viewer);
        assertEquals(corrected.get("calculations"), personal.get("calculations"));
        assertEquals("08:10", personal.get("entryAt").asString());
        assertTrue(personal.get("corrections").get(0).get("correctedByUserId").isNull());
        assertTrue(personal.get("corrections").get(0).get("correctedBy").isNull());

        assertCode(404, "GET", "/me/attendance/" + foreignAttendance, null, viewer);
        assertCode(403, "GET", "/attendance/" + foreignAttendance, null, viewer);
        assertCode(403, "GET", "/workers/" + foreign, null, viewer);
        assertCode(403, "GET", "/workers", null, viewer);
        assertCode(400, "GET", "/me/attendance?from=2026-01-01&to=" + DAY, null, viewer);
        assertCode(403, "POST", "/attendance/check-in", Map.of("workerId", own), viewer);
        assertCode(403, "PUT", "/workers/" + own + "/schedule", Map.of(), viewer);
        assertCode(403, "POST", "/users", Map.of("role", "ADMINISTRATOR"), viewer);

        assertTrue(get("/workers", hr).isArray());
        assertEquals("08:00", get("/workers/" + foreign + "/schedule", hr).get("startTime").asString());
        assertEquals(foreignAttendance, get("/attendance/" + foreignAttendance, hr).get("id").asString());
        assertTrue(get("/reports/daily?date=" + DAY, hr).get("rows").isArray());
        var csv = send("GET", "/reports/daily.csv?date=" + DAY, null, hr);
        assertEquals(200, csv.statusCode());
        assertTrue(csv.headers().firstValue("Content-Type").orElseThrow().contains("text/csv"));
        assertCode(403, "POST", "/workers", Map.of(), hr);
        assertCode(403, "POST", "/attendance/check-out", Map.of(), hr);
        assertCode(403, "PATCH", "/attendance/" + ownAttendance + "/marks", Map.of(), hr);
        assertCode(403, "GET", "/users", null, hr);
        assertCode(403, "GET", "/me", null, hr);
    }

    @Test
    @Order(3)
    void resetsPasswordsWithoutRestartAndRejectsDisabledAccounts() throws Exception {
        String previous = testPassword();
        String next = testPassword();
        var account = user("actualiza-clave", previous, "HUMAN_RESOURCES", null);
        String id = account.get("id").asString();
        var first = get("/session", basic("actualiza-clave", previous));
        assertTrue(passwords.matches(previous, hash(id)));
        var changed = call(200, "PATCH", "/users/" + id + "/password", Map.of("password", next), ADMIN);
        assertEquals(id, changed.get("id").asString());
        assertFalse(changed.has("password"));
        assertTrue(passwords.matches(next, hash(id)));
        assertFalse(passwords.matches(previous, hash(id)));
        assertCode(401, "GET", "/session", null, basic("actualiza-clave", previous));
        assertEquals(first, get("/session", basic("actualiza-clave", next)));

        call(200, "PATCH", "/users/" + id + "/status", Map.of("active", false), ADMIN);
        assertCode(401, "GET", "/session", null, basic("actualiza-clave", next));
        call(200, "PATCH", "/users/" + id + "/status", Map.of("active", true), ADMIN);
        assertEquals(first, get("/session", basic("actualiza-clave", next)));
    }

    @Test
    @Order(4)
    void identifiesBothAdministratorsAndProtectsTheLastActiveOneUnderConcurrency() throws Exception {
        String secondPassword = testPassword();
        var created = user("segunda-admin", secondPassword, "ADMINISTRATOR", null);
        String firstId = get("/session", ADMIN).get("id").asString();
        String secondId = created.get("id").asString();
        String second = basic("segunda-admin", secondPassword);
        assertEquals(secondId, get("/session", second).get("id").asString());

        String attendance = mark(worker("Elena"));
        var firstCorrection = correct(attendance, "08:10", ADMIN).get("corrections").get(0);
        assertEquals(ADMIN_USERNAME, firstCorrection.get("correctedBy").asString());
        assertEquals(firstId, firstCorrection.get("correctedByUserId").asString());
        var secondCorrection = correct(attendance, "08:15", second).get("corrections").valueStream()
                .filter(correction -> secondId.equals(correction.get("correctedByUserId").asString()))
                .findFirst().orElseThrow();
        assertEquals("segunda-admin", secondCorrection.get("correctedBy").asString());
        assertEquals(secondId, secondCorrection.get("correctedByUserId").asString());

        var one = http.sendAsync(request("PATCH", "/users/" + firstId + "/status", Map.of("active", false), ADMIN),
                HttpResponse.BodyHandlers.ofByteArray());
        var two = http.sendAsync(request("PATCH", "/users/" + secondId + "/status", Map.of("active", false), second),
                HttpResponse.BodyHandlers.ofByteArray());
        int firstStatus = one.get(20, TimeUnit.SECONDS).statusCode();
        int secondStatus = two.get(20, TimeUnit.SECONDS).statusCode();
        assertEquals(List.of(200, 409), List.of(firstStatus, secondStatus).stream().sorted().toList());
        assertEquals(1L, jdbc.queryForObject("select count(*) from users where active and role = 'ADMINISTRATOR'", Long.class));
        String survivor = firstStatus == 200 ? second : ADMIN;
        String disabled = firstStatus == 200 ? ADMIN : second;
        assertCode(401, "GET", "/session", null, disabled);
        assertEquals("ADMINISTRATOR", get("/session", survivor).get("role").asString());
        var persisted = get("/attendance/" + attendance, survivor).get("corrections");
        assertEquals(2, persisted.size());
        assertTrue(persisted.valueStream().anyMatch(firstCorrection::equals));
        assertTrue(persisted.valueStream().anyMatch(secondCorrection::equals));
    }

    private String worker(String name) throws Exception {
        return call(201, "POST", "/workers", Map.of("firstNames", name, "lastNames", "Prueba",
                "type", "ADMINISTRATIVE"), ADMIN).get("id").asString();
    }

    private String mark(String employee) throws Exception {
        call(200, "PUT", "/workers/" + employee + "/schedule", Map.of("startTime", "08:00", "endTime", "17:00",
                "toleranceMinutes", 5, "effectiveFrom", DAY.toString()), ADMIN);
        String id = call(201, "POST", "/attendance/check-in", Map.of("workerId", employee, "at", "08:00"),
                ADMIN).get("id").asString();
        call(200, "POST", "/attendance/check-out", Map.of("attendanceId", id, "at", "17:00"), ADMIN);
        return id;
    }

    private JsonNode correct(String id, String time, String actor) throws Exception {
        return call(200, "PATCH", "/attendance/" + id + "/marks",
                Map.of("field", "ENTRY", "at", time, "reason", "Revisión de prueba"), actor);
    }

    private JsonNode user(String name, String password, String role, String workerId) throws Exception {
        Map<String, String> body = workerId == null ? Map.of("username", name, "password", password, "role", role)
                : Map.of("username", name, "password", password, "role", role, "workerId", workerId);
        return call(201, "POST", "/users", body, ADMIN);
    }

    private String hash(String id) {
        return jdbc.queryForObject("select password_hash from users where id = ?", String.class, UUID.fromString(id));
    }

    private JsonNode get(String path, String authorization) throws Exception {
        return call(200, "GET", path, null, authorization);
    }

    private void assertCode(int expected, String method, String path, Object body, String authorization) throws Exception {
        assertEquals(expected, send(method, path, body, authorization).statusCode(), method + " " + path);
    }

    private JsonNode call(int expected, String method, String path, Object body, String authorization) throws Exception {
        var response = send(method, path, body, authorization);
        assertEquals(expected, response.statusCode(), () -> new String(response.body(), StandardCharsets.UTF_8));
        return json.readTree(response.body());
    }

    private HttpResponse<byte[]> send(String method, String path, Object body, String authorization) throws Exception {
        return http.send(request(method, path, body, authorization), HttpResponse.BodyHandlers.ofByteArray());
    }

    private HttpRequest request(String method, String path, Object body, String authorization) {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1" + path))
                .timeout(Duration.ofSeconds(15)).header("X-Attendance-Request", "1");
        if (authorization != null) {
            builder.header("Authorization", authorization);
        }
        if (body != null) {
            builder.header("Content-Type", "application/json");
        }
        return builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build();
    }

    private static String testPassword() {
        return "Prueba!" + UUID.randomUUID();
    }

    private static String basic(String user, String password) {
        return "Basic " + Base64.getEncoder().encodeToString((user + ":" + password).getBytes(StandardCharsets.UTF_8));
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClock {
        @Bean
        @Primary
        Clock scenarioClock() {
            var zone = ZoneId.of("America/Lima");
            return Clock.fixed(DAY.atTime(23, 0).atZone(zone).toInstant(), zone);
        }
    }
}
