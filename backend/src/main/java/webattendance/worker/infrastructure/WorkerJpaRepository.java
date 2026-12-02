package webattendance.worker.infrastructure;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface WorkerJpaRepository extends JpaRepository<WorkerRow, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from WorkerRow w where w.id = :id")
    Optional<WorkerRow> lock(UUID id);

    @Query("select w from WorkerRow w order by coalesce(w.lastNames, w.legacyName), w.firstNames, w.id")
    List<WorkerRow> list();

    @Query(value = """
            select w.* from workers w
            where (select a.active from worker_activity a
                   where a.worker_id = w.id and a.effective_from <= :date
                   order by a.effective_from desc limit 1)
            order by coalesce(w.last_names, w.legacy_name), w.first_names, w.id
            """, nativeQuery = true)
    List<WorkerRow> listActiveOn(LocalDate date);
}
