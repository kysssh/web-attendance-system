package webattendance.justification.infrastructure;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.HashMap;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import webattendance.worker.application.WorkerService;
import webattendance.worker.domain.WorkerType;

/** Ejecutar contra PostgreSQL en una base nueva y descartable. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class Sprint2IT {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 8);
    private static final LocalDate FIRST_DAY = LocalDate.of(2026, 11, 30);
    private static final String SECRET = "Fixture!" + UUID.randomUUID();
    private static final String ORIGIN = "http://localhost:5173";
    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired WorkerService workers;

    @DynamicPropertySource
    static void credentials(DynamicPropertyRegistry registry) {
        registry.add("ATTENDANCE_ADMIN_USERNAME", () -> "sprint2-admin");
        registry.add("ATTENDANCE_ADMIN_PASSWORD", () -> SECRET);
        registry.add("ATTENDANCE_ADMIN_PASSWORD_HASH", () -> "");
    }

    @Test
    void incidentsReviewsReportsAndDownloadsPersistAcrossRequests() throws Exception {
        UUID worker = worker("Ana", WorkerType.TEACHER, true);
        UUID other = worker("Luis", WorkerType.LABORER, true);
        UUID unplanned = worker("Luz", WorkerType.ADMINISTRATIVE, false);
        account("worker", "WORKER", worker);
        account("other", "WORKER", other);
        account("hr", "HUMAN_RESOURCES", null);
        jdbc.update("""
                insert into attendance_records (id, worker_id, worker_type, formal_start_time, formal_end_time,
                    entry_at, exit_at, lunch_deduction_seconds, tolerance_minutes)
                values (?, ?, 'TEACHER', time '08:00', time '17:00', timestamp '2026-12-04 08:07',
                    timestamp '2026-12-04 17:10', 2700, 5),
                       (?, ?, 'LABORER', time '08:00', time '17:00', timestamp '2026-12-07 08:09', null, null, 5)
                """, UUID.randomUUID(), worker, UUID.randomUUID(), other);
        jdbc.update("insert into worker_activity (worker_id, effective_from, active) values (?, date '2026-12-07', false)", worker);

        assertEquals(45, get("/policies", "hr").get("lunchMinutes").asInt());
        assertEquals(403, request("GET", "/policies", "worker", null, null, true).statusCode());
        assertEquals(404, request("GET", "/me/justifications", "hr", null, null, true).statusCode());
        assertTrue(row("/attendance?date=2026-11-30", worker).get("absent").asBoolean());
        assertFalse(row("/attendance?date=2026-11-30", unplanned).get("absent").asBoolean());
        assertFalse(row("/attendance?date=2026-12-05", worker).get("absent").asBoolean());
        assertFalse(row("/attendance?date=2026-12-07", other).get("absent").asBoolean());
        assertFalse(row("/attendance?date=2026-12-08", other).get("absent").asBoolean());

        var incident = get("/me/justifiable?from=2026-11-30&to=2026-11-30", "worker").get(0);
        assertEquals("2026-12-03", incident.get("dueDate").asString());
        assertTrue(incident.get("late").asBoolean());
        var png = png();
        assertEquals(400, submit("2026-12-04", "LATE_ARRIVAL", new byte[]{1, 2}, true).statusCode());
        assertEquals(403, submit("2026-12-04", "LATE_ARRIVAL", png, false).statusCode());
        var absence = body(submit("2026-11-30", "ABSENCE", png, true), 201);
        assertEquals("LATE", absence.get("status").asString());
        var late = body(submit("2026-12-04", "LATE_ARRIVAL", png, true), 201);
        assertEquals("PENDING", late.get("status").asString());
        assertEquals(409, submit("2026-12-04", "LATE_ARRIVAL", png, true).statusCode());
        assertEquals(409, submit("2026-12-05", "ABSENCE", png, true).statusCode());

        String absencePath = "/justifications/" + absence.get("id").asString();
        String latePath = "/justifications/" + late.get("id").asString();
        assertEquals(404, request("GET", absencePath, "other", null, null, true).statusCode());
        assertEquals(404, request("GET", absencePath + "/document", "other", null, null, true).statusCode());
        assertEquals(403, request("GET", "/justifications", "worker", null, null, true).statusCode());
        assertEquals(403, request("PATCH", absencePath + "/admit", "hr", null, null, true).statusCode());
        assertEquals(409, decision(absencePath, "{\"decision\":\"APPROVE\"}").statusCode());
        var admitted = body(request("PATCH", absencePath + "/admit", "admin", null, null, true), 200);
        assertTrue(admitted.get("admitted").asBoolean());
        assertEquals(400, decision(absencePath, "{\"decision\":\"REJECT\"}").statusCode());
        assertEquals("APPROVED", body(decision(absencePath, "{\"decision\":\"APPROVE\"}"), 200).get("status").asString());
        assertEquals("REJECTED", body(decision(latePath, "{\"decision\":\"REJECT\",\"comment\":\"Revisar fecha\"}"), 200)
                .get("status").asString());
        assertEquals(201, submit("2026-12-04", "LATE_ARRIVAL", png, true).statusCode());

        var stored = get(absencePath, "worker");
        assertFalse(stored.get("submittedBy").isNull());
        assertFalse(stored.get("admittedAt").isNull());
        assertFalse(stored.get("decidedBy").isNull());
        assertEquals(1, get("/justifications?status=APPROVED&from=2026-11-30&to=2026-11-30&workerId=" + worker, "hr").size());
        var doc = request("GET", absencePath + "/document", "hr", null, null, true);
        assertEquals(200, doc.statusCode());
        assertArrayEquals(png, doc.body());
        assertTrue(doc.headers().firstValue("Content-Disposition").orElseThrow().contains("attachment"));
        assertTrue(doc.headers().firstValue("Access-Control-Expose-Headers").orElseThrow().contains("Content-Disposition"));
        assertEquals(png.length, jdbc.queryForObject("select octet_length(content) from justification_documents where justification_id = ?",
                Integer.class, UUID.fromString(absence.get("id").asString())));
        assertEquals(2L, jdbc.queryForObject("select count(*) from attendance_records", Long.class));

        var personal = get("/me/attendance?from=2026-11-30&to=2026-11-30", "worker").get(0);
        assertTrue(personal.get("id").isNull());
        assertTrue(personal.get("absent").asBoolean());
        assertTrue(personal.get("justified").asBoolean());
        assertTrue(row("/attendance?date=2026-11-30", worker).get("justified").asBoolean());

        String range = "?from=2026-11-30&to=2026-12-08&type=TEACHER";
        var summary = get("/reports" + range, "hr");
        assertEquals(7, summary.get("workdays").asInt());
        var totals = summary.get("totals");
        assertEquals(1, totals.get("closedDays").asInt());
        assertEquals(4, totals.get("absentDays").asInt());
        assertEquals(1, totals.get("justifiedAbsences").asInt());
        assertEquals(600, totals.get("unrequestedOvertimeSeconds").asInt());
        assertEquals(1, summary.get("rows").size());
        assertEquals(totals.get("workedSeconds"), summary.get("rows").get(0).get("workedSeconds"));
        assertEquals(5, get("/reports" + range + "&view=detail", "hr").get("rows").size());
        assertEquals(400, request("GET", "/reports?from=2025-01-01&to=2026-01-02", "hr", null, null, true).statusCode());
        assertEquals(403, request("GET", "/reports.xlsx" + range, "worker", null, null, true).statusCode());
        assertEquals(0, get("/reports?from=2026-12-07&to=2026-12-07&type=LABORER", "hr")
                .get("totals").get("workedSeconds").asInt());

        var export = request("GET", "/reports.xlsx" + range + "&view=detail", "hr", null, null, true);
        assertEquals(200, export.statusCode());
        assertTrue(export.headers().firstValue("Content-Disposition").orElseThrow().contains("reporte-detail-2026-11-30_2026-12-08.xlsx"));
        try (var workbook = WorkbookFactory.create(new ByteArrayInputStream(export.body()))) {
            var sheet = workbook.getSheet("Detalle");
            assertEquals(7, sheet.getLastRowNum());
            assertTrue(DateUtil.isCellDateFormatted(sheet.getRow(2).getCell(0)));
            assertEquals(FIRST_DAY, sheet.getRow(2).getCell(0).getLocalDateTimeCellValue().toLocalDate());
            assertEquals(totals.get("workedSeconds").asInt() / 60.0,
                    sheet.getRow(sheet.getLastRowNum()).getCell(13).getNumericCellValue());
        }
        assertEquals(200, request("GET", "/reports.xlsx" + range, "hr", null, null, true).statusCode());
        assertEquals(200, request("GET", "/attendance.xlsx?date=2026-11-30", "admin", null, null, true).statusCode());
        var spec = body(request("GET", "/v3/api-docs", null, null, null, true), 200);
        var upload = spec.at("/paths/~1api~1v1~1me~1justifications/post");
        assertEquals("#/components/schemas/JustificationForm", upload.at("/requestBody/content/multipart~1form-data/schema/$ref").asString());
        assertEquals(1, upload.get("parameters").size());
        assertTrue(upload.at("/responses/201/headers/Location").isObject());
        assertEquals("#/components/schemas/JustificationResponse",
                upload.at("/responses/201/content/application~1json/schema/$ref").asString());
        var form = spec.at("/components/schemas/JustificationForm");
        assertEquals(4, form.get("required").size());
        assertEquals("binary", form.at("/properties/file/format").asString());
        int operations = 0;
        for (JsonNode path : spec.get("paths")) operations += path.size();
        assertEquals(38, operations);
    }

    private void account(String name, String role, UUID worker) throws Exception {
        var data = new HashMap<String, Object>();
        data.put("username", "sprint2-" + name);
        data.put("role", role);
        data.put("workerId", worker);
        data.put("password", SECRET);
        body(request("POST", "/users", "admin", "application/json", json.writeValueAsBytes(data), true), 201);
    }

    private UUID worker(String name, WorkerType type, boolean scheduled) {
        UUID id = workers.register(name, "Prueba", type, null, true).id();
        jdbc.update("update worker_activity set effective_from = ? where worker_id = ?", FIRST_DAY, id);
        if (scheduled) {
            jdbc.update("""
                    insert into work_schedules (id, worker_id, start_time, end_time, tolerance_minutes, effective_from)
                    values (?, ?, time '08:00', time '17:00', 5, ?)
                    """, UUID.randomUUID(), id, FIRST_DAY);
        }
        return id;
    }

    private JsonNode row(String path, UUID worker) throws Exception {
        for (JsonNode row : get(path, "admin")) {
            if (row.get("workerId").asString().equals(worker.toString())) return row;
        }
        throw new AssertionError("Missing worker");
    }

    private JsonNode get(String path, String role) throws Exception {
        return body(request("GET", path, role, null, null, true), 200);
    }

    private JsonNode body(HttpResponse<byte[]> response, int status) {
        assertEquals(status, response.statusCode(), () -> new String(response.body(), StandardCharsets.UTF_8));
        return json.readTree(response.body());
    }

    private HttpResponse<byte[]> decision(String path, String content) throws Exception {
        return request("PATCH", path + "/decision", "admin", "application/json", content.getBytes(StandardCharsets.UTF_8), true);
    }

    private HttpResponse<byte[]> submit(String date, String kind, byte[] file, boolean header) throws Exception {
        var envelope = new ByteArrayOutputStream();
        String boundary = "fixture-boundary";
        for (var field : new String[][]{{"date", date}, {"kind", kind}, {"reason", "Documento acreditativo"}}) {
            envelope.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + field[0]
                    + "\"\r\n\r\n" + field[1] + "\r\n").getBytes(StandardCharsets.UTF_8));
        }
        envelope.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"archivo.png\"\r\n"
                + "Content-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        envelope.write(file);
        envelope.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return request("POST", "/me/justifications", "worker", "multipart/form-data; boundary=" + boundary,
                envelope.toByteArray(), header);
    }

    private HttpResponse<byte[]> request(String method, String path, String role, String type, byte[] contents, boolean header)
            throws Exception {
        var uri = URI.create("http://127.0.0.1:" + port + (path.startsWith("/v3/") ? path : "/api/v1" + path));
        var req = HttpRequest.newBuilder(uri).header("Origin", ORIGIN);
        if (header) req.header("X-Attendance-Request", "1");
        if (type != null) req.header("Content-Type", type);
        if (role != null) req.header("Authorization", "Basic " + Base64.getEncoder().encodeToString(
                ("sprint2-" + role + ":" + SECRET).getBytes(StandardCharsets.UTF_8)));
        return http.send(req.method(method, contents == null ? HttpRequest.BodyPublishers.noBody() :
                HttpRequest.BodyPublishers.ofByteArray(contents)).build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private static byte[] png() throws Exception {
        var result = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB), "PNG", result);
        return result.toByteArray();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClock {
        @Bean @Primary
        Clock sprint2Clock() {
            var zone = ZoneId.of("America/Lima");
            return Clock.fixed(TODAY.atTime(18, 0).atZone(zone).toInstant(), zone);
        }
    }
}
