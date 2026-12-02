package webattendance.schedule.domain;

import java.time.LocalTime;
import java.util.Objects;

/** Intervalo formal del mismo día y tolerancia de entrada en minutos. */
public record WorkSchedule(LocalTime startTime, LocalTime endTime, int toleranceMinutes) {

    public static final int MAX_TOLERANCE_MINUTES = 1439;

    public WorkSchedule(LocalTime startTime, LocalTime endTime) {
        this(startTime, endTime, 0);
    }

    public WorkSchedule {
        Objects.requireNonNull(startTime, "La hora de entrada es obligatoria.");
        Objects.requireNonNull(endTime, "La hora de salida es obligatoria.");
        if (startTime.getSecond() != 0 || startTime.getNano() != 0
                || endTime.getSecond() != 0 || endTime.getNano() != 0) {
            throw new IllegalArgumentException("El horario formal debe expresarse en horas y minutos.");
        }
        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("El turno del mismo día requiere una salida posterior a la entrada.");
        }
        if (toleranceMinutes < 0 || toleranceMinutes > MAX_TOLERANCE_MINUTES) {
            throw new IllegalArgumentException("La tolerancia debe estar entre 0 y 1439 minutos.");
        }
    }
}
