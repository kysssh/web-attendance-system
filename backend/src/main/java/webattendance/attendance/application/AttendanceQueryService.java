package webattendance.attendance.application;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toMap;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import webattendance.attendance.domain.Attendance;
import webattendance.attendance.domain.AttendanceCorrection;
import webattendance.attendance.domain.AttendanceCorrectionRepository;
import webattendance.attendance.domain.AttendanceRepository;
import webattendance.calculation.domain.AttendanceCalculator;
import webattendance.schedule.application.WorkScheduleService;
import webattendance.schedule.domain.WorkScheduleVersion;
import webattendance.worker.application.WorkerService;
import webattendance.worker.domain.Worker;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class AttendanceQueryService {

    public record View(Attendance attendance, AttendanceCalculator.Totals calculations,
                       List<AttendanceCorrection> corrections) {}

    private static final Comparator<Worker> WORKER_ORDER = Comparator
            .comparing((Worker worker) -> Objects.toString(worker.lastNames(), worker.legacyName()),
                    String.CASE_INSENSITIVE_ORDER)
            .thenComparing(worker -> Objects.toString(worker.firstNames(), ""), String.CASE_INSENSITIVE_ORDER)
            .thenComparing(Worker::id);

    private final AttendanceRepository attendances;
    private final AttendanceCorrectionRepository corrections;
    private final WorkerService workers;
    private final WorkScheduleService schedules;
    private final AttendanceCalculator calculator;

    public AttendanceQueryService(AttendanceRepository attendances, AttendanceCorrectionRepository corrections,
                                  WorkerService workers, WorkScheduleService schedules, AttendanceCalculator calculator) {
        this.attendances = attendances;
        this.corrections = corrections;
        this.workers = workers;
        this.schedules = schedules;
        this.calculator = calculator;
    }

    public View find(UUID id) {
        return view(attendances.find(id).orElseThrow(AttendanceNotFoundException::new));
    }

    public View view(Attendance attendance) {
        return toView(attendance, corrections.findFor(List.of(attendance.id())));
    }

    public View findForWorker(UUID id, UUID workerId) {
        return view(attendances.findForWorker(id, workerId).orElseThrow(AttendanceNotFoundException::new));
    }

    public List<View> forWorker(UUID workerId, LocalDate from, LocalDate through) {
        long days = ChronoUnit.DAYS.between(from, through);
        if (from.getYear() < 1 || through.getYear() > 9999 || days < 0 || days >= 90) {
            throw new IllegalArgumentException("Indica un intervalo inclusivo válido de hasta 90 días.");
        }
        return toViews(attendances.listForWorker(workerId, from, through));
    }

    public List<AttendanceDayRow> day(LocalDate date) {
        var byWorker = toViews(attendances.listOn(date)).stream()
                .collect(groupingBy(view -> view.attendance().marks().workerId()));

        Map<UUID, Worker> selected = new HashMap<>();
        workers.listActiveOn(date).forEach(worker -> selected.put(worker.id(), worker));
        var markedInactiveIds = byWorker.keySet().stream().filter(id -> !selected.containsKey(id)).toList();
        workers.findAll(markedInactiveIds).forEach(worker -> selected.put(worker.id(), worker));

        var needsSchedule = selected.keySet().stream().filter(id -> !byWorker.containsKey(id)).toList();
        var assigned = schedules.applicable(needsSchedule, date).stream()
                .collect(toMap(WorkScheduleVersion::workerId, version -> version));

        return selected.values().stream().sorted(WORKER_ORDER)
                .map(worker -> new AttendanceDayRow(worker, assigned.get(worker.id()),
                        byWorker.getOrDefault(worker.id(), List.of())))
                .toList();
    }

    private List<View> toViews(List<Attendance> marks) {
        var history = corrections.findFor(marks.stream().map(Attendance::id).toList()).stream()
                .collect(groupingBy(AttendanceCorrection::attendanceId));
        return marks.stream().map(mark -> toView(mark, history.getOrDefault(mark.id(), List.of()))).toList();
    }

    private View toView(Attendance attendance, List<AttendanceCorrection> history) {
        var totals = attendance.marks().isOpen() ? null :
                calculator.calculate(attendance.workerType(), attendance.schedule(), attendance.marks(),
                        attendance.lunchDeduction(), attendance.earlyDepartureAuthorized(), attendance.overtimeRequested());
        return new View(attendance, totals, List.copyOf(history));
    }
}
