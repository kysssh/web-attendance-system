package webattendance.attendance.infrastructure;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import webattendance.calculation.domain.AttendanceCalculator;
import webattendance.calculation.domain.EarlyDepartureCalculator;
import webattendance.calculation.domain.LateArrivalCalculator;
import webattendance.calculation.domain.LunchPolicy;
import webattendance.calculation.domain.OvertimeCalculator;

@Configuration(proxyBeanMethods = false)
class AttendanceConfiguration {

    @Bean
    LunchPolicy lunchPolicy() {
        return new LunchPolicy();
    }

    @Bean
    AttendanceCalculator attendanceCalculator() {
        return new AttendanceCalculator(new EarlyDepartureCalculator(), new LateArrivalCalculator(),
                new OvertimeCalculator());
    }
}
