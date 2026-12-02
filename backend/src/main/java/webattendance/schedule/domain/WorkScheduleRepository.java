package webattendance.schedule.domain;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkScheduleRepository {

    /** Obtiene la última versión no sustituida cuyo inicio sea igual o anterior a la fecha. */
    Optional<WorkScheduleVersion> findApplicable(UUID workerId, LocalDate date);

    List<WorkScheduleVersion> findApplicable(Collection<UUID> workerIds, LocalDate date);

    Optional<WorkScheduleVersion> findStartingOn(UUID workerId, LocalDate date);

    List<WorkScheduleVersion> history(UUID workerId);

    /** Registra una versión inmutable. El llamador debe haber bloqueado el laborador. */
    void insert(WorkScheduleVersion version);

    /** Retira una versión de la selección. Conserva sus horas y su identificador histórico. */
    void supersede(UUID id);
}
