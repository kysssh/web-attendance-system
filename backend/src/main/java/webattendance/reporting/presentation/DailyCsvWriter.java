package webattendance.reporting.presentation;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.StringJoiner;

import webattendance.attendance.presentation.CalculationResponse;
import webattendance.attendance.presentation.DailyAttendanceResponse;

/** Serializa el mismo reporte que sirve el JSON y protege las celdas de texto para hojas de cálculo. */
final class DailyCsvWriter {
    private static final String HEADER = "rowType;date;workerId;firstNames;lastNames;legacyName;workerType;"
            + "formalStartTime;formalEndTime;toleranceMinutes;entryAt;exitAt;status;corrected;requiresReview;"
            + "earlyDepartureAuthorized;overtimeRequested;presenceSeconds;workedSeconds;normalSeconds;"
            + "lunchDeductionSeconds;lateSeconds;lostSeconds;unworkedAuthorizedSeconds;potentialOvertimeSeconds;"
            + "recognizedOvertimeSeconds";

    private DailyCsvWriter() {}

    static byte[] write(DailyReportResponse report) {
        var csv = new StringBuilder("\uFEFF").append(HEADER).append("\r\n");
        for (DailyAttendanceResponse row : report.rows()) {
            StringJoiner line = row("WORKER", row.date(), row.workerId(), row.firstNames(), row.lastNames(),
                    row.legacyName(), row.workerType(), row.formalStartTime(), row.formalEndTime(),
                    row.toleranceMinutes(), row.entryAt(), row.exitAt(), row.status(), row.corrected(),
                    row.requiresReview(), row.earlyDepartureAuthorized(), row.overtimeRequested());
            appendMetrics(line, row.calculations());
            csv.append(line).append("\r\n");
        }
        StringJoiner totals = row("TOTAL", report.date());
        for (int i = 0; i < 15; i++) {
            totals.add("");
        }
        appendMetrics(totals, report.totals());
        csv.append(totals).append("\r\n");
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static StringJoiner row(Object... values) {
        var cells = new StringJoiner(";");
        for (Object value : values) {
            cells.add(escape(value));
        }
        return cells;
    }

    private static void appendMetrics(StringJoiner row, CalculationResponse totals) {
        if (totals == null) {
            for (int i = 0; i < 9; i++) {
                row.add("");
            }
            return;
        }
        row.add(Long.toString(totals.presenceSeconds())).add(Long.toString(totals.workedSeconds()))
                .add(Long.toString(totals.normalSeconds())).add(Long.toString(totals.lunchDeductionSeconds()))
                .add(Long.toString(totals.lateSeconds())).add(Long.toString(totals.lostSeconds()))
                .add(Long.toString(totals.unworkedAuthorizedSeconds())).add(Long.toString(totals.potentialOvertimeSeconds()))
                .add(Long.toString(totals.recognizedOvertimeSeconds()));
    }

    private static String escape(Object value) {
        String cell = Objects.toString(value, "");
        if (value instanceof String && spreadsheetFormula(cell)) {
            cell = "'" + cell;
        }
        if (cell.indexOf(';') >= 0 || cell.indexOf('"') >= 0 || cell.indexOf('\r') >= 0 || cell.indexOf('\n') >= 0) {
            return "\"" + cell.replace("\"", "\"\"") + "\"";
        }
        return cell;
    }

    private static boolean spreadsheetFormula(String text) {
        for (int i = 0; i < text.length(); i++) {
            char character = text.charAt(i);
            if ("=+-@\r\n\t＝＋－＠".indexOf(character) >= 0) {
                return true;
            }
            if (!Character.isWhitespace(character) && !Character.isSpaceChar(character)
                    && character != '\uFEFF' && !Character.isISOControl(character)) {
                return false;
            }
        }
        return false;
    }
}
