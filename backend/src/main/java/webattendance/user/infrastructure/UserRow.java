package webattendance.user.infrastructure;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import webattendance.user.domain.UserAccount;
import webattendance.user.domain.UserCredentials;
import webattendance.user.domain.UserRole;

@Entity
@Table(name = "users")
class UserRow {
    @Id
    private UUID id;

    @Column(nullable = false, length = UserAccount.MAX_USERNAME_LENGTH)
    private String username;

    @Column(name = "password_hash", nullable = false, length = 60)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserRole role;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "worker_id")
    private UUID workerId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected UserRow() {}

    UserRow(UserAccount account, String passwordHash) {
        id = account.id();
        username = account.username();
        this.passwordHash = passwordHash;
        role = account.role();
        active = account.active();
        workerId = account.workerId();
        createdAt = account.createdAt();
    }

    UserAccount toAccount() {
        return new UserAccount(id, username, role, active, workerId, createdAt);
    }

    UserCredentials toCredentials() {
        return new UserCredentials(toAccount(), passwordHash);
    }
}
