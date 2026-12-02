package webattendance.calculation;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import webattendance.attendance.domain.AttendanceRecord;
import webattendance.calculation.domain.EarlyDepartureCalculator;
import webattendance.schedule.domain.WorkSchedule;
import webattendance.worker.domain.Worker;
import webattendance.worker.domain.WorkerType;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EarlyDepartureDemoTest {

    @Test
    void demonstratesSixtyLostMinutesWithTheRealDomainModel() {
        LocalDate exampleDate = LocalDate.of(2026, 4, 15);
        Worker worker = new Worker(new UUID(0L, 1L), "Ana", "Ejemplo", WorkerType.ADMINISTRATIVE, null, true, null);
        WorkSchedule schedule = new WorkSchedule(LocalTime.of(8, 0), LocalTime.of(17, 0));
        AttendanceRecord attendance = new AttendanceRecord(worker.id(), exampleDate.atTime(schedule.startTime()))
                .withExit(exampleDate.atTime(16, 0));
        LocalDateTime formalExit = exampleDate.atTime(schedule.endTime());
        LocalDateTime actualExit = attendance.exitAt().orElseThrow();

        Duration lostTime = new EarlyDepartureCalculator().calculate(formalExit, actualExit);

        assertEquals(worker.id(), attendance.workerId());
        assertEquals(Duration.ofMinutes(60), lostTime);
        System.out.printf("""
                DATOS DE PRUEBA
                Laboradora %s %s (%s)
                Horario formal %s a %s
                Salida real %s
                Tiempo perdido %d minutos
                """, worker.firstNames(), worker.lastNames(), worker.type(), schedule.startTime(), schedule.endTime(),
                actualExit.toLocalTime(), lostTime.toMinutes());
    }
}
