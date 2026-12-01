package webattendance.schedule.domain;

import java.util.Optional;

/** Puerto de persistencia para el único horario formal vigente. */
public interface WorkScheduleRepository {

    /**
     * @return el horario vigente o un resultado vacío si aún no se ha configurado
     */
    Optional<WorkSchedule> findCurrent();

    /**
     * Crea el horario en una operación atómica. Si ya existe, conserva el valor vigente.
     *
     * @param schedule horario válido y no nulo
     * @return {@code true} si se insertó el horario, {@code false} si ya existía
     */
    boolean createIfAbsent(WorkSchedule schedule);

    /**
     * Reemplaza las dos horas en una operación atómica si existe un horario vigente.
     *
     * @param schedule horario válido y no nulo
     * @return {@code true} si existía una fila y se ejecutó la actualización, {@code false} si seguía ausente
     */
    boolean updateIfPresent(WorkSchedule schedule);
}
