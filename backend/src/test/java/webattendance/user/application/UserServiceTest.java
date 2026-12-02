package webattendance.user.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import webattendance.user.domain.UserAccount;
import webattendance.user.domain.UserRepository;
import webattendance.user.domain.UserRole;
import webattendance.worker.application.WorkerService;

class UserServiceTest {
    private final String password = "Aa-" + UUID.randomUUID();
    private final UserRepository repository = mock(UserRepository.class);
    private final WorkerService workers = mock(WorkerService.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final AccountPasswords passwords = new AccountPasswords(encoder);
    private final UserService service = new UserService(repository, workers, passwords,
            Clock.fixed(Instant.parse("2026-12-01T15:30:10.123456789Z"), ZoneOffset.UTC));

    @Test
    void initializesTheFirstAdministratorFromAHashAndSerializesAccountChanges() {
        String hash = encoder.encode(password);
        service.initializeAdministrator("Admin-Local", "", hash);
        var saved = ArgumentCaptor.forClass(UserAccount.class);
        var order = inOrder(repository);
        order.verify(repository).lockAdministratorChanges();
        order.verify(repository).countByRole(UserRole.ADMINISTRATOR);
        order.verify(repository).insert(saved.capture(), org.mockito.ArgumentMatchers.eq(hash));
        assertEquals("admin-local", saved.getValue().username());
        assertEquals(UserRole.ADMINISTRATOR, saved.getValue().role());
        assertEquals(Instant.parse("2026-12-01T15:30:10.123456Z"), saved.getValue().createdAt());
    }

    @Test
    void ignoresBootstrapCredentialsWhenAnAdministrativeAccountAlreadyExists() {
        when(repository.countByRole(UserRole.ADMINISTRATOR)).thenReturn(2L);
        service.initializeAdministrator("", "", "ignored");
        verify(repository, never()).insert(any(), anyString());
    }

    @Test
    void requiresStrongBootstrapAndAccountPasswords() {
        assertThrows(IllegalStateException.class, () -> service.initializeAdministrator("admin", "", ""));
        assertThrows(IllegalStateException.class, () -> service.initializeAdministrator("admin", "", "not-a-bcrypt-hash"));
        assertThrows(IllegalArgumentException.class, () -> passwords.encode("soloLetrasDePrueba"));
        assertThrows(IllegalArgumentException.class, () -> passwords.encode("Aa-" + "á".repeat(36)));
        assertThrows(IllegalArgumentException.class, () -> passwords.encode("Prueba12345\n"));
        assertTrue(encoder.matches(password, passwords.encode(password)));
    }

    @Test
    void createsAWorkerAccountOnlyWithAValidLinkAndKeepsTheCredentialsSeparate() {
        assertThrows(IllegalArgumentException.class, () -> service.create("rosa", password, UserRole.WORKER, null));
        UUID workerId = UUID.randomUUID();
        var saved = service.create("ROSA", password, UserRole.WORKER, workerId);
        verify(workers).find(workerId);
        var hash = ArgumentCaptor.forClass(String.class);
        verify(repository).insert(org.mockito.ArgumentMatchers.eq(saved), hash.capture());
        assertTrue(encoder.matches(password, hash.getValue()));
        assertNotNull(saved.id());
        assertEquals(workerId, saved.workerId());
    }

    @Test
    void rejectsDeactivationOfTheLastActiveAdministratorUnderTheTransactionLock() {
        var account = new UserAccount(UUID.randomUUID(), "admin", UserRole.ADMINISTRATOR, true, null, Instant.EPOCH);
        when(repository.find(account.id())).thenReturn(Optional.of(account));
        when(repository.countActiveByRole(UserRole.ADMINISTRATOR)).thenReturn(1L);
        assertThrows(UserConflictException.class, () -> service.setStatus(account.id(), false));

        var order = inOrder(repository);
        order.verify(repository).lockAdministratorChanges();
        order.verify(repository).find(account.id());
        order.verify(repository).countActiveByRole(UserRole.ADMINISTRATOR);
        verify(repository, never()).updateStatus(account.id(), false);
    }
}
