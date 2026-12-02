package webattendance.reporting.presentation;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;

import webattendance.attendance.presentation.DailyAttendanceResponse;
import webattendance.reporting.application.RangeReportService.Metrics;
import webattendance.reporting.application.RangeReportService.Report;
import webattendance.reporting.application.RangeReportService.View;

final class ExcelReportWriter {
    static final String MEDIA_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private ExcelReportWriter() {}

    static byte[] write(Report report, View view) throws IOException {
        try (var book = new SXSSFWorkbook(100); var output = new ByteArrayOutputStream()) {
            var sheet = book.createSheet(view == View.summary ? "Resumen" : "Detalle");
            var styles = new Styles(book);
            cells(sheet.createRow(0), styles, "Desde", report.from(), "Hasta", report.to(), "Días hábiles", report.workdays());
            String[] columns = view == View.summary ? new String[] {"Ficha", "Nombre", "Tipo", "Cerrados", "Abiertos",
                    "Inasistencias", "Tardanzas", "Inasist. justificadas", "Tard. justificadas", "Trabajado (min)",
                    "Normal (min)", "Extra reconocida (min)", "Extra no reconocida (min)", "Perdido (min)",
                    "No laborado autorizado (min)"} : new String[] {"Fecha", "Ficha", "Nombre", "Tipo", "Estado",
                    "Inicio formal", "Fin formal", "Tolerancia (min)", "Entrada", "Salida", "Inasistencia",
                    "Justificada", "Requiere revisión", "Trabajado (min)", "Normal (min)", "Extra reconocida (min)",
                    "Extra no reconocida (min)", "Perdido (min)", "No laborado autorizado (min)"};
            headings(sheet, styles, columns);

            int i = 2;
            if (view == View.summary) {
                for (var summary : report.workers()) {
                    var worker = summary.worker();
                    var m = summary.metrics();
                    cells(sheet.createRow(i++), styles, worker.id(),
                            name(worker.firstNames(), worker.lastNames(), worker.legacyName()), summary.workerType(),
                            m.closedDays(), m.openDays(), m.absentDays(), m.lateCount(), m.justifiedAbsences(),
                            m.justifiedLateCount(), minutes(m.workedSeconds()), minutes(m.normalSeconds()),
                            minutes(m.recognizedOvertimeSeconds()), minutes(m.unrequestedOvertimeSeconds()),
                            minutes(m.lostSeconds()), minutes(m.unworkedAuthorizedSeconds()));
                }
            } else {
                for (var day : report.rows()) {
                    var row = DailyAttendanceResponse.from(day.date(), day.row());
                    var c = row.calculations();
                    cells(sheet.createRow(i++), styles, row.date(), row.workerId(),
                            name(row.firstNames(), row.lastNames(), row.legacyName()), row.workerType(), row.status(),
                            row.formalStartTime(), row.formalEndTime(), row.toleranceMinutes(), row.entryAt(), row.exitAt(),
                            row.absent(), row.justified(), row.requiresReview(),
                            c == null ? null : minutes(c.workedSeconds()),
                            c == null ? null : minutes(c.normalSeconds()),
                            c == null ? null : minutes(c.recognizedOvertimeSeconds()),
                            c == null ? null : minutes(c.potentialOvertimeSeconds() - c.recognizedOvertimeSeconds()),
                            c == null ? null : minutes(c.lostSeconds()),
                            c == null ? null : minutes(c.unworkedAuthorizedSeconds()));
                }
            }
            totals(sheet.createRow(i), styles, report.totals(), view);
            book.write(output);
            return output.toByteArray();
        }
    }

    private static void headings(Sheet sheet, Styles styles, String[] labels) {
        sheet.createFreezePane(0, 2);
        var row = sheet.createRow(1);
        for (int i = 0; i < labels.length; i++) {
            var cell = row.createCell(i);
            cell.setCellValue(labels[i]);
            cell.setCellStyle(styles.heading);
            int length = labels[i].equals("Ficha") ? 38 : labels[i].equals("Nombre") ? 32 : labels[i].length() + 3;
            sheet.setColumnWidth(i, Math.max(13, length) * 256);
        }
    }

    private static void totals(Row row, Styles styles, Metrics m, View view) {
        cells(row, styles, "TOTAL");
        if (view == View.summary) {
            cellsFrom(row, styles, 3, m.closedDays(), m.openDays(), m.absentDays(), m.lateCount(),
                    m.justifiedAbsences(), m.justifiedLateCount());
        }
        cellsFrom(row, styles, view == View.summary ? 9 : 13, minutes(m.workedSeconds()), minutes(m.normalSeconds()),
                minutes(m.recognizedOvertimeSeconds()), minutes(m.unrequestedOvertimeSeconds()), minutes(m.lostSeconds()),
                minutes(m.unworkedAuthorizedSeconds()));
    }

    private static void cells(Row row, Styles styles, Object... values) {
        cellsFrom(row, styles, 0, values);
    }

    private static void cellsFrom(Row row, Styles styles, int first, Object... values) {
        for (int index = 0; index < values.length; index++) {
            var cell = row.createCell(first + index);
            switch (values[index]) {
                case null -> { }
                case LocalDate date -> {
                    cell.setCellValue(date);
                    cell.setCellStyle(styles.date);
                }
                case Double decimal -> {
                    cell.setCellValue(decimal);
                    cell.setCellStyle(styles.minutes);
                }
                case Number number -> cell.setCellValue(number.doubleValue());
                case Boolean value -> cell.setCellValue(value ? "Sí" : "No");
                case UUID id -> cell.setCellValue(id.toString());
                default -> cell.setCellValue(values[index].toString());
            }
        }
    }

    private static String name(String first, String last, String legacy) {
        return legacy != null && first == null ? legacy : (Objects.toString(first, "") + " " + Objects.toString(last, "")).strip();
    }

    private static double minutes(long seconds) {
        return seconds / 60.0;
    }

    private static final class Styles {
        final CellStyle date;
        final CellStyle minutes;
        final CellStyle heading;

        Styles(SXSSFWorkbook workbook) {
            var formats = workbook.createDataFormat();
            date = workbook.createCellStyle();
            date.setDataFormat(formats.getFormat("yyyy-mm-dd"));
            minutes = workbook.createCellStyle();
            minutes.setDataFormat(formats.getFormat("0.00"));
            heading = workbook.createCellStyle();
            heading.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            heading.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            var font = workbook.createFont();
            font.setColor(IndexedColors.WHITE.getIndex());
            font.setBold(true);
            heading.setFont(font);
        }
    }
}
