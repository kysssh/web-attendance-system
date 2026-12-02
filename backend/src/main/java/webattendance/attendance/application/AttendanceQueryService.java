package webattendance.attendance.application;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toMap;
import static webattendance.justification.domain.Incident.Kind.ABSENCE;
import static webattendance.justification.domain.Incident.Kind.LATE_ARRIVAL;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import webattendance.attendance.domain.Attendance;
import webattendance.attendance.domain.AttendanceCorrection;
import webattendance.attendance.domain.AttendanceCorrectionRepository;
import webattendance.attendance.domain.AttendanceRepository;
import webattendance.calculation.domain.AttendanceCalculator;
import webattendance.justification.domain.Incident;
import webattendance.justification.domain.JustificationRepository;
import webattendance.policy.domain.LaborPolicies;
import webattendance.worker.application.WorkerService;
import webattendance.worker.domain.Worker;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class AttendanceQueryService {
    public record View(Attendance attendance, AttendanceCalculator.Totals calculations,
                       List<AttendanceCorrection> corrections, boolean late, boolean justified) {}
    public record DatedRow(LocalDate date, AttendanceDayRow row) {}

    private record Day(UUID workerId, LocalDate date) {}

    private static final Comparator<Worker> WORKER_ORDER = Comparator
            .comparing((Worker worker) -> Objects.toString(worker.lastNames(), worker.legacyName()),
                    String.CASE_INSENSITIVE_ORDER)
            .thenComparing(worker -> Objects.toString(worker.firstNames(), ""), String.CASE_INSENSITIVE_ORDER)
            .thenComparing(Worker::id);

    private final AttendanceRepository attendances;
    private final AttendanceCorrectionRepository corrections;
    private final WorkerService workers;
    private final AttendanceRoster roster;
    private final AttendanceCalculator calculator;
    private final JustificationRepository justifications;
    private final Clock clock;

    public AttendanceQueryService(AttendanceRepository attendances, AttendanceCorrectionRepository corrections,
                                  WorkerService workers, AttendanceRoster roster, AttendanceCalculator calculator,
                                  JustificationRepository justifications, Clock clock) {
        this.attendances = attendances;
        this.corrections = corrections;
        this.workers = workers;
        this.roster = roster;
        this.calculator = calculator;
        this.justifications = justifications;
        this.clock = clock;
    }

    public View find(UUID id) {
        return view(attendances.find(id).orElseThrow(AttendanceNotFoundException::new));
    }

    public View view(Attendance attendance) {
        var marks = attendance.marks();
        var date = marks.entryAt().toLocalDate();
        return toView(attendance, corrections.findFor(List.of(attendance.id())),
                justifications.approvedBetween(date, date, marks.workerId()));
    }

    public View findForWorker(UUID id, UUID workerId) {
        return view(attendances.findForWorker(id, workerId).orElseThrow(AttendanceNotFoundException::new));
    }

    public List<DatedRow> forWorker(UUID workerId, LocalDate from, LocalDate through) {
        return range(from, through, workerId, 90).reversed();
    }

    public List<AttendanceDayRow> day(LocalDate date) {
        return range(date, date, null, 1).stream().map(DatedRow::row).toList();
    }

    public List<DatedRow> range(LocalDate from, LocalDate through) {
        return range(from, through, null, 366);
    }

    private List<DatedRow> range(LocalDate from, LocalDate through, UUID workerId, int limit) {
        long days = ChronoUnit.DAYS.between(from, through);
        if (from.getYear() < 1 || through.getYear() > 9999 || days < 0 || days >= limit) {
            throw new IllegalArgumentException("Indica un intervalo inclusivo válido de hasta " + limit + " días.");
        }

        var approvals = justifications.approvedBetween(from, through, workerId);
        List<Attendance> marks = workerId == null ? attendances.listBetween(from, through) :
                attendances.listForWorker(workerId, from, through).reversed();
        var byDay = toViews(marks, approvals).stream().collect(groupingBy(view ->
                new Day(view.attendance().marks().workerId(), view.attendance().marks().entryAt().toLocalDate())));
        var planned = roster.list(from, through, workerId).stream()
                .collect(toMap(item -> new Day(item.workerId(), item.date()), item -> item));

        var daysWithData = new HashSet<>(planned.keySet());
        daysWithData.addAll(byDay.keySet());
        var selected = workers.findAll(daysWithData.stream().map(Day::workerId).distinct().toList()).stream()
                .collect(toMap(Worker::id, worker -> worker));
        var today = LocalDate.now(clock);

        return daysWithData.stream()
                .sorted(Comparator.comparing(Day::date).thenComparing(key -> selected.get(key.workerId()), WORKER_ORDER))
                .map(key -> {
                    var intervals = byDay.getOrDefault(key, List.of());
                    var plan = planned.get(key);
                    var version = plan == null ? null : plan.schedule();
                    boolean absent = isAbsence(key.date(), today, version != null, intervals.isEmpty());
                    boolean justified = absent
                            ? approvals.contains(new Incident(key.workerId(), key.date(), ABSENCE))
                            : !intervals.isEmpty() && intervals.getFirst().justified();
                    return new DatedRow(key.date(), new AttendanceDayRow(selected.get(key.workerId()), version,
                            intervals, absent, justified));
                }).toList();
    }

    static boolean isAbsence(LocalDate date, LocalDate today, boolean scheduled, boolean noMarks) {
        return date.isBefore(today) && LaborPolicies.isWorkday(date) && scheduled && noMarks;
    }

    private List<View> toViews(List<Attendance> marks, Set<Incident> approvals) {
        var history = corrections.findFor(marks.stream().map(Attendance::id).toList()).stream()
                .collect(groupingBy(AttendanceCorrection::attendanceId));
        return marks.stream().map(mark -> toView(mark, history.getOrDefault(mark.id(), List.of()), approvals)).toList();
    }

    private View toView(Attendance attendance, List<AttendanceCorrection> history, Set<Incident> approvals) {
        var marks = attendance.marks();
        var totals = marks.isOpen() ? null : calculator.calculate(attendance.workerType(), attendance.schedule(), marks,
                attendance.lunchDeduction(), attendance.earlyDepartureAuthorized(), attendance.overtimeRequested());
        boolean late = calculator.late(attendance.schedule(), marks).isPositive();
        boolean justified = late && approvals.contains(new Incident(marks.workerId(), marks.entryAt().toLocalDate(), LATE_ARRIVAL));
        return new View(attendance, totals, List.copyOf(history), late, justified);
    }
}
