package webattendance.schedule.infrastructure.persistence;

import java.util.Optional;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import webattendance.schedule.domain.WorkSchedule;
import webattendance.schedule.domain.WorkScheduleRepository;

/** Implementa el puerto con la fila de identificador fijo que protege la migración. */
@Repository
class JpaWorkScheduleAdapter implements WorkScheduleRepository {

    private static final short CURRENT_ID = 1;

    private final WorkScheduleJpaRepository repository;

    JpaWorkScheduleAdapter(WorkScheduleJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<WorkSchedule> findCurrent() {
        return repository.findById(CURRENT_ID).map(WorkScheduleRow::toDomain);
    }

    @Override
    @Transactional
    public boolean createIfAbsent(WorkSchedule schedule) {
        return repository.insertIfAbsent(CURRENT_ID, schedule.startTime(), schedule.endTime()) == 1;
    }

    @Override
    @Transactional
    public boolean updateIfPresent(WorkSchedule schedule) {
        return repository.updateIfPresent(CURRENT_ID, schedule.startTime(), schedule.endTime()) == 1;
    }
}
