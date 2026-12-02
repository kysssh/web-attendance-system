package webattendance.schedule.application;

import java.util.Objects;
import java.util.Optional;

import webattendance.schedule.domain.WorkSchedule;
import webattendance.schedule.domain.WorkScheduleRepository;

/** Coordina la creación, consulta y actualización del horario formal único. */
public final class WorkScheduleService {

    private final WorkScheduleRepository repository;

    /**
     * @param repository puerto que garantiza las operaciones condicionales del horario vigente
     * @throws NullPointerException si el repositorio es nulo
     */
    public WorkScheduleService(WorkScheduleRepository repository) {
        this.repository = Objects.requireNonNull(repository, "El repositorio de horarios es obligatorio.");
    }

    /**
     * Registra el primer horario formal.
     *
     * @param schedule horario validado
     * @return el horario que se registró
     * @throws NullPointerException si el horario es nulo
     * @throws WorkScheduleAlreadyExistsException si ya existe un horario formal
     */
    public WorkSchedule create(WorkSchedule schedule) {
        Objects.requireNonNull(schedule, "El horario es obligatorio.");
        if (!repository.createIfAbsent(schedule)) {
            throw new WorkScheduleAlreadyExistsException();
        }
        return schedule;
    }

    /**
     * @return el horario actual o un resultado vacío mientras no esté configurado
     */
    public Optional<WorkSchedule> findCurrent() {
        return repository.findCurrent();
    }

    /**
     * Cambia las horas del horario vigente.
     *
     * @param schedule horario validado que reemplazará al vigente
     * @return el horario enviado para la actualización
     * @throws NullPointerException si el horario es nulo
     * @throws WorkScheduleNotFoundException si todavía no se ha configurado un horario
     */
    public WorkSchedule update(WorkSchedule schedule) {
        Objects.requireNonNull(schedule, "El horario es obligatorio.");
        if (!repository.updateIfPresent(schedule)) {
            throw new WorkScheduleNotFoundException();
        }
        return schedule;
    }
}
