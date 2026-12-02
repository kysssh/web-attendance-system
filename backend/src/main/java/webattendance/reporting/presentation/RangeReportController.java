package webattendance.reporting.presentation;

import java.io.IOException;
import java.time.LocalDate;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import webattendance.reporting.application.RangeReportService;
import webattendance.reporting.application.RangeReportService.Report;
import webattendance.reporting.application.RangeReportService.View;
import webattendance.worker.domain.WorkerType;

@RestController
class RangeReportController {
    private final RangeReportService reports;

    RangeReportController(RangeReportService reports) {
        this.reports = reports;
    }

    @GetMapping(value = "/api/v1/reports", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Consultar el resumen o detalle de asistencia por rango",
            description = "Las dos fechas son inclusivas. Máximo 366 días. Las jornadas abiertas no suman duraciones.")
    RangeReportResponse range(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) WorkerType type, @RequestParam(defaultValue = "summary") View view) {
        return RangeReportResponse.from(reports.range(from, to, type), view);
    }

    @GetMapping(value = "/api/v1/reports.xlsx", produces = ExcelReportWriter.MEDIA_TYPE)
    @Operation(summary = "Descargar el reporte por rango en Excel")
    ResponseEntity<byte[]> rangeExcel(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) WorkerType type, @RequestParam(defaultValue = "summary") View view) throws IOException {
        return download(reports.range(from, to, type), view, "reporte-" + view + "-" + from + "_" + to + ".xlsx");
    }

    @GetMapping(value = "/api/v1/attendance.xlsx", produces = ExcelReportWriter.MEDIA_TYPE)
    @Operation(summary = "Descargar la asistencia diaria en Excel")
    ResponseEntity<byte[]> dailyExcel(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date)
            throws IOException {
        return download(reports.day(date), View.detail, "asistencia-" + date + ".xlsx");
    }

    private static ResponseEntity<byte[]> download(Report report, View view, String name) throws IOException {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(ExcelReportWriter.MEDIA_TYPE))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .body(ExcelReportWriter.write(report, view));
    }
}
