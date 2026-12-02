package webattendance.attendance.infrastructure;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Reloj compartido para la fecha operativa y las marcas del servidor. */
@Configuration(proxyBeanMethods = false)
class AttendanceClockConfiguration {

    @Bean
    Clock attendanceClock(@Value("${attendance.zone:America/Lima}") String zone) {
        return Clock.system(ZoneId.of(zone));
    }
}
