package webattendance.schedule.infrastructure;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import webattendance.schedule.application.WorkScheduleService;
import webattendance.schedule.domain.WorkScheduleRepository;

/** Ensambla el caso de uso de horario con el adaptador de persistencia disponible. */
@Configuration(proxyBeanMethods = false)
public class ScheduleConfiguration {

    @Bean
    WorkScheduleService workScheduleService(WorkScheduleRepository repository) {
        return new WorkScheduleService(repository);
    }
}
