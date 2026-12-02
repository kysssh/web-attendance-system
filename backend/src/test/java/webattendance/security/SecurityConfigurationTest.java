package webattendance.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import webattendance.user.domain.UserAccount;
import webattendance.user.domain.UserCredentials;
import webattendance.user.domain.UserRepository;
import webattendance.user.domain.UserRole;

class SecurityConfigurationTest {
    private static final String PASSWORD = "Prueba-" + UUID.randomUUID();
    private final SecurityConfiguration configuration = new SecurityConfiguration();
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);

    @Test
    void loadsThePersistedPrincipalAndKeepsCredentialsUsableAfterErasingACopy() {
        var repository = mock(UserRepository.class);
        var account = new UserAccount(UUID.randomUUID(), "rosa", UserRole.WORKER, true, UUID.randomUUID(), Instant.EPOCH);
        when(repository.findCredentials("rosa")).thenReturn(Optional.of(new UserCredentials(account, encoder.encode(PASSWORD))));
        var details = new PersistentUserDetailsService(repository);
        var first = (AuthenticatedUser) details.loadUserByUsername(" ROSA ");

        assertEquals(account, first.account());
        assertEquals("ROLE_WORKER", first.getAuthorities().iterator().next().getAuthority());
        assertTrue(encoder.matches(PASSWORD, first.getPassword()));
        ((CredentialsContainer) first).eraseCredentials();
        assertTrue(encoder.matches(PASSWORD, details.loadUserByUsername("rosa").getPassword()));
        assertThrows(UsernameNotFoundException.class, () -> details.loadUserByUsername("no-existe"));
    }

    @Test
    void respectsThePersistedDisabledStatusAndKeepsUnknownRoutesOutsideThePolicy() {
        var repository = mock(UserRepository.class);
        var account = new UserAccount(UUID.randomUUID(), "admin", UserRole.ADMINISTRATOR, false, null, Instant.EPOCH);
        when(repository.findCredentials("admin")).thenReturn(Optional.of(new UserCredentials(account, encoder.encode(PASSWORD))));
        assertFalse(new PersistentUserDetailsService(repository).loadUserByUsername("admin").isEnabled());
        assertThrows(IllegalStateException.class, () -> ApiAccessPolicy.required(HttpMethod.GET, "/api/v1/unknown"));
    }

    @Test
    void rejectsCredentialsBeyondTheBcryptByteLimit() {
        var applicationEncoder = configuration.passwordEncoder();
        String maximum = "1-" + "A".repeat(70);
        String encoded = applicationEncoder.encode(maximum);
        assertTrue(applicationEncoder.matches(maximum, encoded));
        assertFalse(applicationEncoder.matches(maximum + "suffix", encoded));
    }

    @Test
    void requiresExactOriginsAndAllowsCorrectionsAndCsvHeaders() {
        assertThrows(IllegalStateException.class, () -> configuration.attendanceCors("*"));
        var cors = configuration.attendanceCors("http://localhost:5173");
        var apiCors = cors.getCorsConfiguration(new MockHttpServletRequest("OPTIONS", "/api/v1/workers"));
        assertEquals("http://localhost:5173", apiCors.checkOrigin("http://localhost:5173"));
        assertFalse(apiCors.getAllowedOrigins().contains("https://unconfigured.example"));
        assertTrue(apiCors.getAllowedMethods().contains("PATCH"));
        assertTrue(apiCors.getExposedHeaders().contains("Content-Disposition"));
        assertTrue(apiCors.getExposedHeaders().contains("Retry-After"));
    }
}
