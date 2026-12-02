package webattendance.calculation.domain;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;

import webattendance.worker.domain.WorkerType;

/** Selecciona una política de horas extras por categoría laboral. */
public final class OvertimeCalculator {

    public enum Recognition { PENDING, FULL, EXCESS }

    public enum AppliedPolicy { PENDING, FULL, EXCESS, ACTA }

    public enum Status { BELOW_THRESHOLD, PENDING_APPROVAL, PROVISIONAL }

    /** El reconocimiento ausente indica que falta aprobar una política aplicable. */
    public record Result(Duration potential, Duration recognized, Status status, AppliedPolicy policy) {}

    private final Map<WorkerType, Policy> policies;

    public OvertimeCalculator(Recognition recognition) {
        Objects.requireNonNull(recognition);
        policies = Map.of(
                WorkerType.ADMINISTRATIVE, new ThresholdPolicy(Duration.ofMinutes(120), recognition),
                WorkerType.LABORER, new ThresholdPolicy(Duration.ofMinutes(180), recognition),
                WorkerType.TEACHER, new TeachingPolicy());
    }

    public Result calculate(WorkerType workerType, LocalDateTime formalExit, LocalDateTime actualExit) {
        Duration additional = Duration.between(formalExit, actualExit);
        return policies.get(Objects.requireNonNull(workerType))
                .evaluate(additional.isNegative() ? Duration.ZERO : additional);
    }

    private interface Policy {
        Result evaluate(Duration potential);
    }

    private record ThresholdPolicy(Duration threshold, Recognition recognition) implements Policy {
        @Override
        public Result evaluate(Duration potential) {
            AppliedPolicy policy = switch (recognition) {
                case PENDING -> AppliedPolicy.PENDING;
                case FULL -> AppliedPolicy.FULL;
                case EXCESS -> AppliedPolicy.EXCESS;
            };
            if (potential.compareTo(threshold) < 0) {
                return new Result(potential, Duration.ZERO, Status.BELOW_THRESHOLD, policy);
            }
            return switch (recognition) {
                case PENDING -> new Result(potential, null, Status.PENDING_APPROVAL, policy);
                case FULL -> new Result(potential, potential, Status.PROVISIONAL, policy);
                case EXCESS -> new Result(potential, potential.minus(threshold), Status.PROVISIONAL, policy);
            };
        }
    }

    private static final class TeachingPolicy implements Policy {
        @Override
        public Result evaluate(Duration potential) {
            Status status = potential.isZero() ? Status.BELOW_THRESHOLD : Status.PROVISIONAL;
            return new Result(potential, potential, status, AppliedPolicy.ACTA);
        }
    }
}
