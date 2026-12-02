package webattendance.attendance.infrastructure;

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Opt-in HTTP and PostgreSQL test for an empty, disposable database. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "attendance.overtime.recognition=FULL")
class AttendanceFlowIT {

    private static final String ADMIN_PASSWORD = UUID.randomUUID().toString();
    private static final String ADMIN = authorization("admin", ADMIN_PASSWORD);
    private static final LocalDate DAY = LocalDate.of(2026, 4, 15);
    private static final String ATTENDANCE = "/api/v1/attendance";
    private final JsonMapper json = JsonMapper.builder().build();
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private final int port;
    private final ScenarioClock clock;

    @Autowired
    AttendanceFlowIT(@LocalServerPort int port, ScenarioClock clock) {
        this.port = port;
        this.clock = clock;
    }

    @DynamicPropertySource
    static void authorizeAdministrator(DynamicPropertyRegistry registry) {
        registry.add("ATTENDANCE_ADMIN_PASSWORD", () -> ADMIN_PASSWORD);
    }

    @Test
    void authenticatesSerializesMarksAndPreservesTheHistoricalScheduleAndDailyLunch() throws Exception {
        String schedule = "/api/v1/schedule";
        assertEquals(401, send("GET", schedule, null, null).statusCode());
        assertEquals(404, send("GET", schedule, ADMIN, null).statusCode(), "Usa una base de pruebas vacía.");
        expect(201, send("POST", schedule, ADMIN, """
                {"startTime":"08:00","endTime":"17:00"}
                """));
        expect(201, register("Rosa Docente", "TEACHER"));
        expect(201, register("Luis Obrero", "LABORER"));
        var worker = expect(201, register("Ana Administrativa", "ADMINISTRATIVE"));
        String workerId = worker.get("id").asString();
        String workerAuth = authorization(workerId, worker.get("initialPassword").asString());

        clock.setTime(8, 0);
        assertEquals(403, send("GET", ATTENDANCE, workerAuth, null).statusCode());
        assertEquals(403, send("POST", ATTENDANCE + "/check-in", ADMIN, null).statusCode());
        var checkedIn = expect(201, concurrentPost(ATTENDANCE + "/check-in", workerAuth, null, 201));
        String firstId = checkedIn.get("id").asString();
        assertEquals(workerId, checkedIn.get("workerId").asString());
        assertTrue(checkedIn.get("calculations").isNull());
        String checkOutBody = "{\"attendanceId\":\"" + firstId + "\"}";
        assertEquals(403, send("POST", ATTENDANCE + "/check-out", workerAuth, checkOutBody).statusCode());
        assertEquals(400, send("POST", ATTENDANCE + "/check-out", ADMIN, "{}").statusCode());
        assertEquals(404, send("GET", ATTENDANCE + "/" + UUID.randomUUID(), ADMIN, null).statusCode());

        expect(200, send("PUT", schedule, ADMIN, """
                {"startTime":"09:00","endTime":"18:00"}
                """));
        clock.setTime(16, 0);
        var checkedOut = expect(200, concurrentPost(ATTENDANCE + "/check-out", ADMIN, checkOutBody, 200));
        assertTrue(checkedOut.get("formalEndTime").asString().startsWith("17:00"));
        assertEquals(3600L, checkedOut.get("calculations").get("earlyDepartureSeconds").asLong());
        assertEquals(2700L, checkedOut.get("calculations").get("lunchDeductionSeconds").asLong());

        clock.setTime(17, 0);
        var second = expect(201, send("POST", ATTENDANCE + "/check-in", workerAuth, null));
        String secondId = second.get("id").asString();
        clock.setTime(20, 0);
        expect(200, send("POST", ATTENDANCE + "/check-out", ADMIN,
                "{\"attendanceId\":\"" + secondId + "\"}"));
        var storedSecond = expect(200, send("GET", ATTENDANCE + "/" + secondId, ADMIN, null));
        assertTrue(storedSecond.get("formalEndTime").asString().startsWith("18:00"));
        assertEquals(0L, storedSecond.get("calculations").get("lunchDeductionSeconds").asLong());
        assertEquals(7200L, storedSecond.get("calculations").get("recognizedOvertimeSeconds").asLong());
        assertEquals("PROVISIONAL", storedSecond.get("calculations").get("overtimeStatus").asString());
    }

    private HttpResponse<String> register(String name, String type) throws Exception {
        return send("POST", "/api/v1/workers", ADMIN, "{\"name\":\"" + name + "\",\"type\":\"" + type + "\"}");
    }

    private HttpResponse<String> concurrentPost(String path, String authentication, String body, int success) throws Exception {
        var one = client.sendAsync(request("POST", path, authentication, body), HttpResponse.BodyHandlers.ofString());
        var two = client.sendAsync(request("POST", path, authentication, body), HttpResponse.BodyHandlers.ofString());
        List<HttpResponse<String>> responses = List.of(one.get(20, TimeUnit.SECONDS), two.get(20, TimeUnit.SECONDS));
        assertEquals(List.of(success, 409), responses.stream().map(HttpResponse::statusCode).sorted().toList());
        return responses.stream().filter(response -> response.statusCode() == success).findFirst().orElseThrow();
    }

    private HttpResponse<String> send(String method, String path, String authentication, String body) throws Exception {
        return client.send(request(method, path, authentication, body), HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest request(String method, String path, String authentication, String body) {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(15))
                .header("X-Attendance-Request", "1");
        if (authentication != null) {
            builder.header("Authorization", authentication);
        }
        if (body != null) {
            builder.header("Content-Type", "application/json");
        }
        return builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body)).build();
    }

    private JsonNode expect(int status, HttpResponse<String> response) {
        assertEquals(status, response.statusCode());
        return json.readTree(response.body());
    }

    private static String authorization(String username, String password) {
        return "Basic " + Base64.getEncoder().encodeToString((username + ":" + password).getBytes(StandardCharsets.UTF_8));
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class TestClockConfiguration {
        @Bean
        @Primary
        ScenarioClock scenarioClock() {
            return new ScenarioClock();
        }
    }

    static final class ScenarioClock extends Clock {
        private static final ZoneId ZONE = ZoneId.of("America/Lima");
        private volatile Instant current = DAY.atStartOfDay(ZONE).toInstant();

        void setTime(int hour, int minute) {
            current = DAY.atTime(hour, minute).atZone(ZONE).toInstant();
        }

        @Override
        public ZoneId getZone() {
            return ZONE;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(current, zone);
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
