package webattendance.attendance.infrastructure;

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
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Ejecutar contra una base PostgreSQL descartable y vacía. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AttendanceFlowIT {
    private static final String PASSWORD = UUID.randomUUID().toString();
    private static final String ADMIN = authorization("admin", PASSWORD);
    private static final String ATTENDANCE = "/attendance";
    private static final String WORKERS = "/workers";
    private final JsonMapper json = JsonMapper.builder().build();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final int port;
    private final ScenarioClock clock;

    @Autowired
    AttendanceFlowIT(@LocalServerPort int port, ScenarioClock clock) {
        this.port = port;
        this.clock = clock;
    }

    @DynamicPropertySource
    static void administrator(DynamicPropertyRegistry registry) {
        registry.add("ATTENDANCE_ADMIN_USERNAME", () -> "admin");
        registry.add("ATTENDANCE_ADMIN_PASSWORD", () -> PASSWORD);
        registry.add("ATTENDANCE_ADMIN_PASSWORD_HASH", () -> "");
        registry.add("ATTENDANCE_ALLOWED_ORIGINS", () -> "http://localhost:5173");
    }

    @Test
    void guardsEveryBusinessOperationAndAllowsAdministrativeCorsPreflight() throws Exception {
        clock.at(LocalDate.of(2026, 4, 10), 18, 0);
        String worker = addWorker("Rosa", "TEACHER");
        var body = Map.of("workerId", worker, "at", "08:00", "isAdmin", true);
        var unauthorized = expect(401, send("POST", ATTENDANCE + "/check-in", body, null, true));
        assertEquals(401, json.readTree(unauthorized.body()).get("status").asInt());
        assertEquals(401, send("GET", "/session", null, authorization(worker, PASSWORD), true).statusCode());
        assertEquals("ADMINISTRATOR", get("/session").get("role").asString());
        assertEquals(400, send("POST", ATTENDANCE + "/check-in", body, ADMIN, true).statusCode());
        assertEquals(403, send("GET", "/schedule", null, ADMIN, true).statusCode());

        String correction = ATTENDANCE + "/" + UUID.randomUUID() + "/marks";
        assertEquals(403, send("PATCH", correction, Map.of(), ADMIN, false).statusCode());
        var preflight = HttpRequest.newBuilder(uri(correction))
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .header("Origin", "http://localhost:5173").header("Access-Control-Request-Method", "PATCH")
                .header("Access-Control-Request-Headers", "authorization,content-type,x-attendance-request").build();
        var allowed = expect(200, http.send(preflight, HttpResponse.BodyHandlers.ofByteArray()));
        assertEquals("http://localhost:5173", allowed.headers().firstValue("Access-Control-Allow-Origin").orElseThrow());
        assertTrue(allowed.headers().firstValue("Access-Control-Allow-Methods").orElseThrow().contains("PATCH"));
    }

    @Test
    void serializesScheduleVersionsAndMarksAndPreservesTheSnapshotWhenCorrecting() throws Exception {
        LocalDate today = LocalDate.of(2026, 4, 15);
        clock.at(today, 20, 30);
        var profile = Map.of("firstNames", "Ana", "lastNames", "Ejemplo", "type", "ADMINISTRATIVE", "dni", "00123456");
        String worker = call(201, "POST", WORKERS, profile).get("id").asString();
        assertEquals(409, send("POST", WORKERS, profile, ADMIN, true).statusCode());
        String other = addWorker("Juan", "ADMINISTRATIVE");
        assertEquals(409, send("POST", ATTENDANCE + "/check-in", Map.of("workerId", worker), ADMIN, true).statusCode());
        assertEquals(400, send("PUT", schedule(worker), scheduleBody(today, "22:00", "05:00", 5), ADMIN, true).statusCode());

        var initial = scheduleBody(today, "08:00", "17:00", 5);
        var assignments = concurrent("PUT", schedule(worker), initial);
        assertEquals(List.of(200, 200), statuses(assignments));
        String snapshot = json.readTree(assignments.getFirst().body()).get("id").asString();
        assertEquals(snapshot, json.readTree(assignments.getLast().body()).get("id").asString());
        assign(other, today, "09:00", "18:00", 0);
        assign(other, today.plusDays(1), "11:00", "19:00", 0);
        assertEquals("09:00", get(schedule(other)).get("startTime").asString());

        assertEquals(400, send("POST", ATTENDANCE + "/check-in", Map.of("workerId", worker, "at", "21:00"),
                ADMIN, true).statusCode());
        var opened = concurrent("POST", ATTENDANCE + "/check-in", Map.of("workerId", worker, "at", "08:06"));
        assertEquals(List.of(201, 409), statuses(opened));
        var open = successful(opened, 201);
        String id = open.get("id").asString();
        assertEquals(snapshot, open.get("scheduleId").asString());
        assertEquals("08:06", open.get("entryAt").asString());
        assertTrue(open.get("calculations").isNull());

        var edited = call(200, "PUT", WORKERS + "/" + worker,
                Map.of("firstNames", "Ana", "lastNames", "Ejemplo", "type", "TEACHER", "active", true));
        assertEquals(worker, edited.get("id").asString());
        assertEquals("TEACHER", edited.get("type").asString());
        assign(worker, today, "10:00", "19:00", 15);
        var history = get(schedule(worker) + "/history");
        assertEquals(2, history.size());
        assertFalse(history.get(0).get("superseded").asBoolean());
        assertEquals(snapshot, history.get(1).get("id").asString());
        assertTrue(history.get(1).get("superseded").asBoolean());
        assertEquals("09:00", get(schedule(other)).get("startTime").asString());

        assertEquals(409, send("POST", ATTENDANCE + "/check-out", Map.of("attendanceId", id, "at", "07:00"),
                ADMIN, true).statusCode());
        assertEquals(400, send("POST", ATTENDANCE + "/check-out", Map.of("attendanceId", id, "at", "21:00"),
                ADMIN, true).statusCode());
        var exits = concurrent("POST", ATTENDANCE + "/check-out",
                Map.of("attendanceId", id, "at", "19:10", "overtimeRequested", true));
        assertEquals(List.of(200, 409), statuses(exits));
        var closed = successful(exits, 200);
        assertEquals("ADMINISTRATIVE", closed.get("workerType").asString());
        assertEquals(5, closed.get("toleranceMinutes").asInt());
        assertEquals("17:00", closed.get("formalEndTime").asString());
        assertEquals(7800, closed.get("calculations").get("recognizedOvertimeSeconds").asLong());
        assertEquals(360, closed.get("calculations").get("lostSeconds").asLong());
        assertEquals(409, send("POST", ATTENDANCE + "/check-in", Map.of("workerId", worker, "at", "20:00"),
                ADMIN, true).statusCode());

        String correction = ATTENDANCE + "/" + id + "/marks";
        assertEquals(400, send("PATCH", correction, Map.of("field", "ENTRY", "at", "08:04", "reason", " "),
                ADMIN, true).statusCode());
        assertEquals(409, send("PATCH", correction, Map.of("field", "ENTRY", "at", "20:00", "reason", "Fuera del intervalo"),
                ADMIN, true).statusCode());
        clock.plusNanos(123_456_789);
        var corrected = call(200, "PATCH", correction, Map.of("field", "ENTRY", "at", "08:04", "reason", "Hora verificada"));
        var audit = corrected.get("corrections").get(0);
        assertEquals("08:06", audit.get("previousAt").asString());
        assertEquals("08:04", audit.get("newAt").asString());
        assertEquals("admin", audit.get("correctedBy").asString());
        assertEquals(get("/session").get("id").asString(), audit.get("correctedByUserId").asString());
        assertEquals("2026-04-16T01:30:00.123456Z", audit.get("correctedAt").asString());
        assertTrue(corrected.get("corrected").asBoolean());
        assertEquals(0, corrected.get("calculations").get("lateSeconds").asLong());
        assertEquals(7800, corrected.get("calculations").get("recognizedOvertimeSeconds").asLong());

        clock.at(today.plusDays(1), 20, 30);
        assertEquals("11:00", get(schedule(other)).get("startTime").asString());
        assertEquals(corrected, get(ATTENDANCE + "/" + id));
    }

    @Test
    void producesOneDailyRowPerLaborerAndConsistentJsonAndCsvTotals() throws Exception {
        LocalDate date = LocalDate.of(2026, 4, 20);
        clock.at(date, 21, 0);
        String regular = addWorker("=1+1;\"Ána\"", "ADMINISTRATIVE");
        String authorized = addWorker("Pedro", "LABORER");
        String open = addWorker("María", "TEACHER");
        String pending = addWorker("Lucía", "TEACHER");
        String inactive = addWorker("Iván", "LABORER");
        for (String worker : List.of(regular, authorized, open, pending)) {
            assign(worker, date, "08:00", "17:00", 0);
        }
        call(200, "PUT", WORKERS + "/" + inactive, Map.of("firstNames", "Iván", "lastNames", "Ejemplo",
                "type", "LABORER", "active", false));
        assertEquals(409, send("POST", ATTENDANCE + "/check-in", Map.of("workerId", inactive), ADMIN, true).statusCode());
        var standard = close(checkIn(regular, "08:30"), "17:40", false);
        var early = close(checkIn(authorized, "08:00"), "15:30", true);
        checkIn(open, "08:00");

        var calculated = standard.get("calculations");
        assertEquals(33000, calculated.get("presenceSeconds").asLong());
        assertEquals(30300, calculated.get("workedSeconds").asLong());
        assertEquals(27900, calculated.get("normalSeconds").asLong());
        assertEquals(1800, calculated.get("lostSeconds").asLong());
        assertEquals(2400, calculated.get("potentialOvertimeSeconds").asLong());
        assertEquals(5400, early.get("calculations").get("unworkedAuthorizedSeconds").asLong());
        assertEquals(0, early.get("calculations").get("lostSeconds").asLong());

        assertEquals(400, send("GET", ATTENDANCE, null, ADMIN, true).statusCode());
        var panel = get(ATTENDANCE + "?date=" + date);
        var pendingRow = findRow(panel, pending);
        assertEquals("NO_ENTRY", pendingRow.get("status").asString());
        assertEquals("08:00", pendingRow.get("formalStartTime").asString());
        assertTrue(pendingRow.get("calculations").isNull());
        assertEquals("OPEN", findRow(panel, open).get("status").asString());
        assertFalse(panel.valueStream().anyMatch(row -> row.get("workerId").asString().equals(inactive)));
        var report = get("/reports/daily?date=" + date);
        assertEquals(panel, report.get("rows"));
        assertEquals(2, report.get("finalizedRows").asInt());
        var totals = report.get("totals");
        assertEquals(54600, totals.get("workedSeconds").asLong());
        assertEquals(52200, totals.get("normalSeconds").asLong());
        assertEquals(1800, totals.get("lostSeconds").asLong());
        assertEquals(5400, totals.get("unworkedAuthorizedSeconds").asLong());

        var csvRequest = request("GET", "/reports/daily.csv?date=" + date, null, ADMIN, true)
                .header("Origin", "http://localhost:5173").build();
        var response = expect(200, http.send(csvRequest, HttpResponse.BodyHandlers.ofByteArray()));
        assertTrue(response.headers().firstValue("Content-Type").orElseThrow().contains("text/csv"));
        assertTrue(response.headers().firstValue("Access-Control-Expose-Headers").orElseThrow().contains("Content-Disposition"));
        assertTrue(response.headers().firstValue("Content-Disposition").orElseThrow().contains("asistencia-" + date + ".csv"));
        String csv = new String(response.body(), StandardCharsets.UTF_8);
        assertTrue(csv.startsWith("\uFEFFrowType;date;workerId;firstNames;"));
        assertTrue(csv.contains("\"'=1+1;\"\"Ána\"\"\""));
        var lines = csv.lines().toList();
        assertEquals(panel.size() + 2, lines.size());
        String[] headings = lines.getFirst().split(";");
        String[] cells = lines.getLast().split(";", -1);
        assertEquals(headings.length, cells.length);
        assertEquals("TOTAL", cells[0]);
        for (int index = 17; index < headings.length; index++) {
            assertEquals(totals.get(headings[index]).asString(), cells[index]);
        }
    }

    @Test
    void closesAPastOpenRecordWithExplicitTimeAndKeepsArchivedLaborersInHistory() throws Exception {
        LocalDate today = LocalDate.of(2026, 4, 25);
        clock.at(today, 16, 0);
        String worker = addWorker("Carla", "TEACHER");
        assign(worker, today, "08:00", "17:00", 0);
        String id = checkIn(worker, "08:00");

        LocalDate next = today.plusDays(1);
        clock.at(next, 19, 0);
        var profile = Map.of("firstNames", "Carla", "lastNames", "Ejemplo", "type", "TEACHER", "active", false);
        call(200, "PUT", WORKERS + "/" + worker, profile);
        assertEquals(409, send("POST", ATTENDANCE + "/check-out", Map.of("attendanceId", id), ADMIN, true).statusCode());
        var closed = call(200, "POST", ATTENDANCE + "/check-out",
                Map.of("attendanceId", id, "at", "17:01", "overtimeRequested", true));
        assertEquals(today.toString(), closed.get("date").asString());
        assertEquals(60, closed.get("calculations").get("recognizedOvertimeSeconds").asLong());
        assertEquals("CLOSED", findRow(get(ATTENDANCE + "?date=" + today), worker).get("status").asString());
        assertFalse(get(ATTENDANCE + "?date=" + next).valueStream()
                .anyMatch(row -> row.get("workerId").asString().equals(worker)));
        call(200, "PUT", WORKERS + "/" + worker, Map.of("firstNames", "Carla", "lastNames", "Ejemplo",
                "type", "TEACHER", "active", true));
        assertEquals("NO_ENTRY", findRow(get(ATTENDANCE + "?date=" + next), worker).get("status").asString());
    }

    private JsonNode findRow(JsonNode rows, String worker) {
        return rows.valueStream().filter(row -> row.get("workerId").asString().equals(worker)).findFirst().orElseThrow();
    }

    private String addWorker(String firstNames, String type) throws Exception {
        return call(201, "POST", WORKERS, Map.of("firstNames", firstNames, "lastNames", "Ejemplo", "type", type))
                .get("id").asString();
    }

    private String schedule(String worker) {
        return WORKERS + "/" + worker + "/schedule";
    }

    private void assign(String worker, LocalDate from, String start, String end, int tolerance) throws Exception {
        call(200, "PUT", schedule(worker), scheduleBody(from, start, end, tolerance));
    }

    private Map<String, Object> scheduleBody(LocalDate from, String start, String end, int tolerance) {
        return Map.of("startTime", start, "endTime", end, "toleranceMinutes", tolerance, "effectiveFrom", from.toString());
    }

    private String checkIn(String worker, String time) throws Exception {
        return call(201, "POST", ATTENDANCE + "/check-in", Map.of("workerId", worker, "at", time)).get("id").asString();
    }

    private JsonNode close(String id, String time, boolean authorized) throws Exception {
        return call(200, "POST", ATTENDANCE + "/check-out",
                Map.of("attendanceId", id, "at", time, "earlyDepartureAuthorized", authorized));
    }

    private JsonNode get(String path) throws Exception {
        return call(200, "GET", path, null);
    }

    private JsonNode call(int status, String method, String path, Object body) throws Exception {
        return json.readTree(expect(status, send(method, path, body, ADMIN, true)).body());
    }

    private HttpResponse<byte[]> send(String method, String path, Object body, String auth, boolean header) throws Exception {
        return http.send(request(method, path, body, auth, header).build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private List<HttpResponse<byte[]>> concurrent(String method, String path, Object body) throws Exception {
        var one = http.sendAsync(request(method, path, body, ADMIN, true).build(), HttpResponse.BodyHandlers.ofByteArray());
        var two = http.sendAsync(request(method, path, body, ADMIN, true).build(), HttpResponse.BodyHandlers.ofByteArray());
        return List.of(one.get(25, TimeUnit.SECONDS), two.get(25, TimeUnit.SECONDS));
    }

    private List<Integer> statuses(List<HttpResponse<byte[]>> responses) {
        return responses.stream().map(HttpResponse::statusCode).sorted().toList();
    }

    private JsonNode successful(List<HttpResponse<byte[]>> responses, int status) {
        return json.readTree(responses.stream().filter(response -> response.statusCode() == status)
                .findFirst().orElseThrow().body());
    }

    private HttpResponse<byte[]> expect(int status, HttpResponse<byte[]> response) {
        assertEquals(status, response.statusCode(), () -> new String(response.body(), StandardCharsets.UTF_8));
        return response;
    }

    private HttpRequest.Builder request(String method, String path, Object body, String auth, boolean header) {
        var request = HttpRequest.newBuilder(uri(path)).timeout(Duration.ofSeconds(20));
        if (auth != null) {
            request.header("Authorization", auth);
        }
        if (header) {
            request.header("X-Attendance-Request", "1");
        }
        if (body != null) {
            request.header("Content-Type", "application/json");
        }
        return request.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + "/api/v1" + path);
    }

    private static String authorization(String name, String password) {
        return "Basic " + Base64.getEncoder().encodeToString((name + ":" + password).getBytes(StandardCharsets.UTF_8));
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ClockConfiguration {
        @Bean
        @Primary
        ScenarioClock scenarioClock() {
            return new ScenarioClock();
        }
    }

    static final class ScenarioClock extends Clock {
        private static final ZoneId ZONE = ZoneId.of("America/Lima");
        private volatile Instant instant = Instant.parse("2026-04-01T12:00:00Z");

        void at(LocalDate date, int hour, int minute) {
            instant = date.atTime(hour, minute).atZone(ZONE).toInstant();
        }

        void plusNanos(long nanos) {
            instant = instant.plusNanos(nanos);
        }

        @Override
        public ZoneId getZone() {
            return ZONE;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(instant, zone);
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
