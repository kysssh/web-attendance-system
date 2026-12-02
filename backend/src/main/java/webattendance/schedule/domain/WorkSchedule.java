package webattendance.schedule.domain;

import java.time.LocalTime;
import java.util.Objects;

/**
 * Horario formal de un turno del mismo día, con precisión de minutos.
 * El soporte para turnos que cruzan la medianoche requiere una regla funcional adicional.
 *
 * @param startTime hora formal de entrada
 * @param endTime hora formal de salida
 */
public record WorkSchedule(LocalTime startTime, LocalTime endTime) {

    /**
     * Construye un intervalo formal con la entrada anterior a la salida.
     *
     * @param startTime hora formal de entrada
     * @param endTime hora formal de salida
     * @throws NullPointerException si falta alguna hora
     * @throws IllegalArgumentException si hay segundos, fracciones o un intervalo fuera del alcance actual
     */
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
    }
}
