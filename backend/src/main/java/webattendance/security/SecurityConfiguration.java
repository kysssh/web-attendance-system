package webattendance.security;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import webattendance.worker.application.WorkerCredentialLookup;

@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {
    static final String ADMINISTRATOR = "ADMINISTRATOR";
    static final String WORKER = "WORKER";
    private static final String ADMIN_USERNAME = "admin";

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    UserDetailsService attendanceUsers(
            WorkerCredentialLookup workerCredentials,
            PasswordEncoder passwordEncoder,
            @Value("${ATTENDANCE_ADMIN_PASSWORD:}") String adminPassword) {
        if (adminPassword.isBlank() || adminPassword.length() < 12
                || adminPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException(
                    "Configura ATTENDANCE_ADMIN_PASSWORD con al menos 12 caracteres y hasta 72 bytes UTF-8.");
        }
        var administrator = User.withUsername(ADMIN_USERNAME)
                .password(passwordEncoder.encode(adminPassword))
                .roles(ADMINISTRATOR)
                .build();
        return username -> {
            if (ADMIN_USERNAME.equals(username)) {
                return User.withUserDetails(administrator).build();
            }
            UUID workerId = parseWorkerId(username);
            var passwordHash = workerCredentials.findPasswordHash(workerId)
                    .orElseThrow(SecurityConfiguration::unknownUser);
            return User.withUsername(workerId.toString()).password(passwordHash).roles(WORKER).build();
        };
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    SecurityFilterChain securityFilterChain(HttpSecurity http, UrlBasedCorsConfigurationSource attendanceCors)
            throws Exception {
        return http
                .cors(cors -> cors.configurationSource(attendanceCors))
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, exception) ->
                                SecurityProblems.unauthenticated(response))
                        .accessDeniedHandler((request, response, exception) -> SecurityProblems.forbidden(response)))
                .httpBasic(basic -> basic.authenticationEntryPoint((request, response, exception) ->
                        SecurityProblems.unauthenticated(response)))
                .authorizeHttpRequests(access -> access
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/swagger-ui.html", "/swagger-ui/**",
                                "/v3/api-docs", "/v3/api-docs/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/session", "/api/v1/schedule").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/schedule").hasRole(ADMINISTRATOR)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/schedule").hasRole(ADMINISTRATOR)
                        .requestMatchers(HttpMethod.POST, "/api/v1/workers").hasRole(ADMINISTRATOR)
                        .requestMatchers(HttpMethod.GET, "/api/v1/workers", "/api/v1/workers/*").hasRole(ADMINISTRATOR)
                        .requestMatchers(HttpMethod.POST, "/api/v1/attendance/check-in").hasRole(WORKER)
                        .requestMatchers(HttpMethod.POST, "/api/v1/attendance/check-out").hasRole(ADMINISTRATOR)
                        .requestMatchers(HttpMethod.GET, "/api/v1/attendance", "/api/v1/attendance/*")
                        .hasRole(ADMINISTRATOR)
                        .anyRequest().denyAll())
                .addFilterAfter(new RequiredRequestHeaderFilter(), AuthorizationFilter.class)
                .build();
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    UrlBasedCorsConfigurationSource attendanceCors(
            @Value("${ATTENDANCE_ALLOWED_ORIGINS:http://localhost:5173,http://127.0.0.1:5173}") String origins) {
        var allowed = Arrays.stream(origins.split(",")).map(String::strip).filter(value -> !value.isEmpty()).toList();
        allowed.forEach(SecurityConfiguration::validateOrigin);

        var configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(allowed);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "OPTIONS"));
        configuration.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE,
                RequiredRequestHeaderFilter.HEADER));
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);
        return source;
    }

    private static UUID parseWorkerId(String username) {
        try {
            var workerId = UUID.fromString(username);
            if (workerId.toString().equals(username)) {
                return workerId;
            }
        } catch (IllegalArgumentException ignored) {
            // El único nombre no UUID permitido es el de la cuenta administrativa.
        }
        throw unknownUser();
    }

    private static UsernameNotFoundException unknownUser() {
        return new UsernameNotFoundException("Cuenta desconocida.");
    }

    private static void validateOrigin(String value) {
        var origin = URI.create(value);
        if ((!"http".equals(origin.getScheme()) && !"https".equals(origin.getScheme())) || origin.getHost() == null
                || origin.getUserInfo() != null || !origin.getPath().isEmpty()
                || origin.getQuery() != null || origin.getFragment() != null) {
            throw new IllegalStateException("ATTENDANCE_ALLOWED_ORIGINS debe contener orígenes HTTP(S) exactos.");
        }
    }
}
