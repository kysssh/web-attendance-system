package webattendance.user.infrastructure;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import webattendance.user.application.UserService;

@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
class AdministratorBootstrap {

    @Bean
    ApplicationRunner initializeAttendanceAdministrator(
            UserService users,
            @Value("${ATTENDANCE_ADMIN_USERNAME:admin}") String username,
            @Value("${ATTENDANCE_ADMIN_PASSWORD:}") String rawPassword,
            @Value("${ATTENDANCE_ADMIN_PASSWORD_HASH:}") String hash) {
        return args -> users.initializeAdministrator(username, rawPassword, hash);
    }
}
