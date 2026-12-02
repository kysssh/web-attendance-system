package webattendance.calculation.domain;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;

import webattendance.worker.domain.WorkerType;

/** Aplica umbrales inclusivos por categoría y la solicitud registrada para cada asistencia. */
public final class OvertimeCalculator {

    public record Result(Duration potential, Duration recognized) {}

    private final Map<WorkerType, Policy> policies = Map.of(
            WorkerType.ADMINISTRATIVE, new ThresholdPolicy(Duration.ofMinutes(120)),
            WorkerType.LABORER, new ThresholdPolicy(Duration.ofMinutes(180)),
            WorkerType.TEACHER, new ThresholdPolicy(Duration.ofMinutes(1)));

    public Result calculate(WorkerType type, LocalDateTime formalExit, LocalDateTime actualExit, boolean requested) {
        Duration additional = Duration.between(formalExit, actualExit);
        Duration potential = additional.isNegative() ? Duration.ZERO : additional;
        return new Result(potential, policies.get(type).recognize(potential, requested));
    }

    private interface Policy {
        Duration recognize(Duration potential, boolean requested);
    }

    private record ThresholdPolicy(Duration threshold) implements Policy {
        @Override
        public Duration recognize(Duration potential, boolean requested) {
            return requested && potential.compareTo(threshold) >= 0 ? potential : Duration.ZERO;
        }
    }
}
