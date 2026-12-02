package webattendance.reporting.presentation;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import webattendance.reporting.application.DailyReportService;

@RestController
@RequestMapping("/api/v1/reports")
public class DailyReportController {

    private final DailyReportService reports;

    public DailyReportController(DailyReportService reports) {
        this.reports = reports;
    }

    @GetMapping(value = "/daily", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Consultar el reporte diario con totales de asistencias cerradas y calculables")
    DailyReportResponse json(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return DailyReportResponse.from(reports.daily(date));
    }

    @GetMapping(value = "/daily.csv", produces = "text/csv")
    @Operation(summary = "Descargar el mismo reporte en CSV UTF-8 con BOM y separador punto y coma")
    @ApiResponse(responseCode = "200", description = "Reporte descargable",
            content = @Content(mediaType = "text/csv", schema = @Schema(type = "string", format = "binary")),
            headers = @Header(name = HttpHeaders.CONTENT_DISPOSITION, description = "Nombre de descarga",
                    schema = @Schema(type = "string")))
    ResponseEntity<byte[]> csv(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        var report = DailyReportResponse.from(reports.daily(date));
        String attachment = ContentDisposition.attachment().filename("asistencia-" + date + ".csv").build().toString();
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, attachment).body(DailyCsvWriter.write(report));
    }
}
