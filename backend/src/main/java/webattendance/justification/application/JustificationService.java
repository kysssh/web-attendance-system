package webattendance.justification.application;

import static webattendance.justification.domain.Incident.Kind.ABSENCE;
import static webattendance.justification.domain.Incident.Kind.LATE_ARRIVAL;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import webattendance.attendance.application.AttendanceDayRow;
import webattendance.attendance.application.AttendanceQueryService;
import webattendance.justification.application.DocumentValidator.Document;
import webattendance.justification.domain.Incident;
import webattendance.justification.domain.Incident.Kind;
import webattendance.justification.domain.Justification;
import webattendance.justification.domain.Justification.Decision;
import webattendance.justification.domain.Justification.Status;
import webattendance.justification.domain.JustificationRepository;
import webattendance.policy.domain.LaborPolicies;
import webattendance.user.application.WorkerNotLinkedException;
import webattendance.user.domain.UserAccount;
import webattendance.user.domain.UserRole;
import webattendance.worker.application.WorkerService;

@Service
@Transactional(readOnly = true)
public class JustificationService {
    public record EligibleIncident(LocalDate date, Kind kind, LocalDate dueDate, boolean late) {}

    private final JustificationRepository repository;
    private final AttendanceQueryService attendances;
    private final WorkerService workers;
    private final Clock clock;

    public JustificationService(JustificationRepository repository, AttendanceQueryService attendances,
                                WorkerService workers, Clock clock) {
        this.repository = repository;
        this.attendances = attendances;
        this.workers = workers;
        this.clock = clock;
    }

    public List<Justification> own(UserAccount account) {
        return repository.list(null, null, null, linkedWorker(account));
    }

    public List<Justification> list(Status status, LocalDate from, LocalDate to, UUID workerId) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("La fecha desde debe ser anterior o igual a la fecha hasta.");
        }
        return repository.list(status, from, to, workerId);
    }

    public List<EligibleIncident> eligible(UserAccount account, LocalDate from, LocalDate to) {
        UUID workerId = linkedWorker(account);
        LocalDate today = LocalDate.now(clock);
        LocalDate end = to != null ? to : today;
        LocalDate start = from != null ? from : end.minusDays(89);
        var days = attendances.forWorker(workerId, start, end);
        var claimed = repository.list(null, start, end, workerId).stream()
                .filter(request -> request.status() != Status.REJECTED).map(Justification::incident)
                .collect(Collectors.toSet());
        return days.stream().filter(day -> !day.date().isAfter(today))
                .flatMap(day -> kind(day.row()).stream().map(kind -> new Incident(workerId, day.date(), kind)))
                .filter(incident -> !claimed.contains(incident))
                .map(incident -> {
                    LocalDate due = LaborPolicies.justificationDeadline(incident.date());
                    return new EligibleIncident(incident.date(), incident.kind(), due, today.isAfter(due));
                }).toList();
    }

    @Transactional
    public Justification submit(UserAccount account, LocalDate date, Kind kind, String reason, Document document) {
        UUID workerId = linkedWorker(account);
        String text = requiredText(reason, "El motivo");
        workers.lock(workerId);
        LocalDate today = LocalDate.now(clock);
        if (date.isAfter(today) || attendances.forWorker(workerId, date, date).stream()
                .noneMatch(day -> kind(day.row()).filter(kind::equals).isPresent())) {
            throw new JustificationConflictException("La fecha no contiene una incidencia de ese tipo para la ficha.");
        }

        LocalDate due = LaborPolicies.justificationDeadline(date);
        var request = new Justification(UUID.randomUUID(), new Incident(workerId, date, kind), text,
                document.name(), document.contentType(), document.bytes().length, due,
                today.isAfter(due) ? Status.LATE : Status.PENDING, account.id(),
                clock.instant().truncatedTo(ChronoUnit.MICROS), null, null, null, null, null);
        repository.insert(request, document.bytes());
        return request;
    }

    public Justification visible(UUID id, UserAccount account) {
        var request = repository.find(id).orElseThrow(JustificationNotFoundException::new);
        if (account.role() == UserRole.WORKER && !request.incident().workerId().equals(account.workerId())) {
            throw new JustificationNotFoundException();
        }
        return request;
    }

    public Document download(UUID id, UserAccount account) {
        var request = visible(id, account);
        return new Document(request.fileName(), request.contentType(), repository.document(id));
    }

    @Transactional
    public Justification admit(UUID id, UserAccount account) {
        var request = locked(id);
        if (request.status() != Status.LATE) {
            throw new JustificationConflictException("Solo se admiten las solicitudes fuera de plazo.");
        }
        repository.admit(id, account.id(), clock.instant());
        return repository.find(id).orElseThrow();
    }

    @Transactional
    public Justification decide(UUID id, UserAccount account, Decision decision, String comment) {
        var request = locked(id);
        if (request.status() != Status.PENDING) {
            throw new JustificationConflictException("Solo se resuelven solicitudes en revisión. Admite primero las que están fuera de plazo.");
        }
        String text = comment == null || comment.isBlank() ? null : requiredText(comment, "El comentario");
        if (decision == Decision.REJECT && text == null) {
            throw new IllegalArgumentException("El rechazo requiere un comentario.");
        }
        repository.decide(id, decision == Decision.APPROVE ? Status.APPROVED : Status.REJECTED,
                account.id(), clock.instant(), text);
        return repository.find(id).orElseThrow();
    }

    private Justification locked(UUID id) {
        return repository.lock(id).orElseThrow(JustificationNotFoundException::new);
    }

    private static UUID linkedWorker(UserAccount account) {
        if (account.workerId() == null) throw new WorkerNotLinkedException();
        return account.workerId();
    }

    private static Optional<Kind> kind(AttendanceDayRow day) {
        if (day.absent()) return Optional.of(ABSENCE);
        return day.late() ? Optional.of(LATE_ARRIVAL) : Optional.empty();
    }

    private static String requiredText(String value, String label) {
        if (value == null || value.isBlank() || value.strip().length() > 1000 || value.indexOf(0) >= 0) {
            throw new IllegalArgumentException(label + " debe contener entre 1 y 1000 caracteres válidos.");
        }
        return value.strip();
    }
}
