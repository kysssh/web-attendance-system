package webattendance.attendance.infrastructure;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import webattendance.calculation.domain.AttendanceCalculator;
import webattendance.calculation.domain.EarlyDepartureCalculator;
import webattendance.calculation.domain.LunchPolicy;
import webattendance.calculation.domain.OvertimeCalculator;

@Configuration(proxyBeanMethods = false)
class AttendanceConfiguration {

    @Bean
    LunchPolicy lunchPolicy() {
        return new LunchPolicy();
    }

    @Bean
    AttendanceCalculator attendanceCalculator(LunchPolicy lunch,
            @Value("${attendance.overtime.recognition:PENDING}") OvertimeCalculator.Recognition recognition) {
        return new AttendanceCalculator(new EarlyDepartureCalculator(), new OvertimeCalculator(recognition), lunch);
    }
}
