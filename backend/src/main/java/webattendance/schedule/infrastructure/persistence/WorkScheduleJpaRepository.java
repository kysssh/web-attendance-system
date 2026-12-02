package webattendance.schedule.infrastructure.persistence;

import java.time.LocalTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** Operaciones de Spring Data necesarias para leer y escribir la fila única. */
interface WorkScheduleJpaRepository extends Repository<WorkScheduleRow, Short> {

    Optional<WorkScheduleRow> findById(Short id);

    @Modifying
    @Query(value = """
            INSERT INTO work_schedule (id, start_time, end_time)
            VALUES (:scheduleId, :startTime, :endTime)
            ON CONFLICT (id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("scheduleId") short scheduleId,
            @Param("startTime") LocalTime startTime, @Param("endTime") LocalTime endTime);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE WorkScheduleRow schedule
            SET schedule.startTime = :startTime, schedule.endTime = :endTime
            WHERE schedule.id = :scheduleId
            """)
    int updateIfPresent(@Param("scheduleId") short scheduleId,
            @Param("startTime") LocalTime startTime, @Param("endTime") LocalTime endTime);
}
