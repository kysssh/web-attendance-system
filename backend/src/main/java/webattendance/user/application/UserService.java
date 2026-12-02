package webattendance.user.application;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import webattendance.user.domain.UserAccount;
import webattendance.user.domain.UserRepository;
import webattendance.user.domain.UserRole;
import webattendance.worker.application.WorkerService;

@Service
@Transactional(readOnly = true)
public class UserService {
    private static final String ADMIN_ONLY = "hasRole('ADMINISTRATOR')";
    private final UserRepository users;
    private final WorkerService workers;
    private final AccountPasswords passwords;
    private final Clock clock;

    UserService(UserRepository users, WorkerService workers, AccountPasswords passwords, Clock clock) {
        this.users = users;
        this.workers = workers;
        this.passwords = passwords;
        this.clock = clock;
    }

    @PreAuthorize(ADMIN_ONLY)
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public UserAccount create(String username, String password, UserRole role, UUID workerId) {
        var account = newAccount(username, role, workerId);
        if (workerId != null) {
            workers.find(workerId);
        }
        String encoded = passwords.encode(password);
        if (role == UserRole.ADMINISTRATOR) {
            users.lockAdministratorChanges();
        }
        users.insert(account, encoded);
        return account;
    }

    @PreAuthorize(ADMIN_ONLY)
    public List<UserAccount> list() {
        return users.list();
    }

    @PreAuthorize(ADMIN_ONLY)
    public UserAccount find(UUID id) {
        return required(id);
    }

    @PreAuthorize(ADMIN_ONLY)
    @Transactional
    public UserAccount resetPassword(UUID id, String password) {
        required(id);
        users.updatePassword(id, passwords.encode(password));
        return required(id);
    }

    @PreAuthorize("isAuthenticated() and #id == principal.account().id()")
    @Transactional
    public void changeOwnPassword(UUID id, String currentPassword, String newPassword) {
        var credentials = users.findCredentials(id).orElseThrow(UserNotFoundException::new);
        var currentHash = credentials.passwordHash();
        var newHash = passwords.encodeReplacement(currentPassword, newPassword, currentHash);
        if (!users.updatePasswordIfCurrent(id, currentHash, newHash)) {
            throw new IllegalArgumentException(AccountPasswords.INVALID_CURRENT);
        }
    }

    @PreAuthorize(ADMIN_ONLY)
    @Transactional
    public UserAccount linkWorker(UUID id, UUID workerId) {
        var account = required(id);
        if (Objects.equals(account.workerId(), workerId)) {
            return account;
        }
        var linked = account.withWorkerId(workerId);
        if (workerId != null) {
            workers.find(workerId);
        }
        users.updateWorker(linked.id(), linked.workerId());
        return required(id);
    }

    @PreAuthorize(ADMIN_ONLY)
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public UserAccount setStatus(UUID id, boolean active) {
        users.lockAdministratorChanges();
        var account = required(id);
        if (account.active() == active) {
            return account;
        }
        if (!active && account.role() == UserRole.ADMINISTRATOR
                && users.countActiveByRole(UserRole.ADMINISTRATOR) <= 1) {
            throw new UserConflictException("Debe quedar al menos una cuenta administrativa activa.");
        }
        users.updateStatus(id, active);
        return account.withActive(active);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void initializeAdministrator(String username, String rawPassword, String hash) {
        users.lockAdministratorChanges();
        if (users.countByRole(UserRole.ADMINISTRATOR) != 0) {
            return;
        }
        var administrator = newAccount(username, UserRole.ADMINISTRATOR, null);
        users.insert(administrator, passwords.bootstrapHash(rawPassword, hash));
    }

    private UserAccount newAccount(String username, UserRole role, UUID workerId) {
        return new UserAccount(UUID.randomUUID(), username, role, true, workerId,
                clock.instant().truncatedTo(ChronoUnit.MICROS));
    }

    private UserAccount required(UUID id) {
        return users.find(id).orElseThrow(UserNotFoundException::new);
    }
}
