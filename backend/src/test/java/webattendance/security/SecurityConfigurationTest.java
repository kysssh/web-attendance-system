package webattendance.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class SecurityConfigurationTest {
    private static final String ADMIN_PASSWORD = "test-admin-password";
    private static final String WORKER_PASSWORD = "test-worker-password";
    private final SecurityConfiguration configuration = new SecurityConfiguration();
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);

    @Test
    void keepsAdministratorCredentialUsableAfterAuthenticationErasesTheCopy() {
        var users = configuration.attendanceUsers(id -> Optional.empty(), encoder, ADMIN_PASSWORD);
        var first = users.loadUserByUsername("admin");
        assertEquals("ROLE_ADMINISTRATOR", first.getAuthorities().iterator().next().getAuthority());
        assertTrue(encoder.matches(ADMIN_PASSWORD, first.getPassword()));
        ((CredentialsContainer) first).eraseCredentials();
        assertTrue(encoder.matches(ADMIN_PASSWORD, users.loadUserByUsername("admin").getPassword()));
    }

    @Test
    void authenticatesCanonicalWorkerUuidWithOnlyTheWorkerRole() {
        var worker = UUID.randomUUID();
        var passwordHash = encoder.encode(WORKER_PASSWORD);
        var users = configuration.attendanceUsers(
                id -> worker.equals(id) ? Optional.of(passwordHash) : Optional.empty(), encoder, ADMIN_PASSWORD);
        var account = users.loadUserByUsername(worker.toString());

        assertEquals(worker.toString(), account.getUsername());
        assertEquals("ROLE_WORKER", account.getAuthorities().iterator().next().getAuthority());
        assertTrue(encoder.matches(WORKER_PASSWORD, account.getPassword()));
        assertThrows(UsernameNotFoundException.class, () -> users.loadUserByUsername("neither-account"));
        assertThrows(UsernameNotFoundException.class, () -> users.loadUserByUsername(UUID.randomUUID().toString()));
    }

    @Test
    void requiresAnAdministratorPasswordAndValidCorsOrigins() {
        assertThrows(IllegalStateException.class,
                () -> configuration.attendanceUsers(id -> Optional.empty(), encoder, ""));
        assertThrows(IllegalStateException.class, () -> configuration.attendanceCors("*"));

        var cors = configuration.attendanceCors("http://localhost:5173");
        var request = new MockHttpServletRequest("OPTIONS", "/api/v1/workers");
        var apiCors = cors.getCorsConfiguration(request);
        assertNotNull(apiCors);
        assertEquals("http://localhost:5173", apiCors.checkOrigin("http://localhost:5173"));
        assertFalse(apiCors.getAllowedOrigins().contains("https://unconfigured.example"));
    }
}
