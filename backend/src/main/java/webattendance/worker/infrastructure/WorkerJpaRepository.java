package webattendance.worker.infrastructure;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

interface WorkerJpaRepository extends Repository<WorkerRow, UUID> {
    Optional<WorkerRow> findById(UUID id);

    List<WorkerRow> findAllByOrderByNameAscIdAsc();

    @Query("select worker.passwordHash from WorkerRow worker where worker.id = :id")
    Optional<String> findPasswordHash(@Param("id") UUID id);
}
