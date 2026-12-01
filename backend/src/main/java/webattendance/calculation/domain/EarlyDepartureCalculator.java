package webattendance.calculation.domain;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/** Calcula la duración base de horas perdidas por salida anticipada. */
public final class EarlyDepartureCalculator {

    /**
     * Calcula la diferencia exacta entre la salida real y la formal, con un mínimo de cero.
     * Ambas fechas y horas deben pertenecer al mismo contexto temporal local.
     *
     * @param formalDeparture fecha y hora de salida formal
     * @param actualDeparture fecha y hora de salida real
     * @return duración no negativa, sin redondeo ni tolerancia
     * @throws NullPointerException si falta alguna fecha y hora
     */
    public Duration calculate(LocalDateTime formalDeparture, LocalDateTime actualDeparture) {
        Objects.requireNonNull(formalDeparture, "La salida formal es obligatoria.");
        Objects.requireNonNull(actualDeparture, "La salida real es obligatoria.");
        Duration timeLost = Duration.between(actualDeparture, formalDeparture);
        return timeLost.isNegative() ? Duration.ZERO : timeLost;
    }
}
