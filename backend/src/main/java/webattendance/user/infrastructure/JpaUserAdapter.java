package webattendance.user.infrastructure;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import webattendance.user.domain.UserAccount;
import webattendance.user.domain.UserCredentials;
import webattendance.user.domain.UserRepository;
import webattendance.user.domain.UserRole;

@Repository
class JpaUserAdapter implements UserRepository {
    // Clave de bloqueo reservada a los cambios de cuentas administrativas del proyecto.
    private static final int LOCK_NAMESPACE = 1_763_150_102;
    private static final int ADMINISTRATORS_LOCK = 1;

    private final UserJpaRepository rows;
    private final EntityManager entityManager;
    private final JdbcTemplate jdbc;

    JpaUserAdapter(UserJpaRepository rows, EntityManager entityManager, JdbcTemplate jdbc) {
        this.rows = rows;
        this.entityManager = entityManager;
        this.jdbc = jdbc;
    }

    @Override
    public Optional<UserCredentials> findCredentials(String username) {
        return rows.findByUsername(username).map(UserRow::toCredentials);
    }

    @Override
    public Optional<UserCredentials> findCredentials(UUID id) {
        return rows.findById(id).map(UserRow::toCredentials);
    }

    @Override
    public Optional<UserAccount> find(UUID id) {
        return rows.findById(id).map(UserRow::toAccount);
    }

    @Override
    public List<UserAccount> list() {
        return rows.findAllByOrderByUsernameAsc().stream().map(UserRow::toAccount).toList();
    }

    @Override
    public void insert(UserAccount account, String passwordHash) {
        entityManager.persist(new UserRow(account, passwordHash));
        entityManager.flush();
    }

    @Override
    public void updatePassword(UUID id, String passwordHash) {
        rows.updatePassword(id, passwordHash);
    }

    @Override
    public boolean updatePasswordIfCurrent(UUID id, String currentHash, String newHash) {
        return rows.updatePasswordIfCurrent(id, currentHash, newHash) == 1;
    }

    @Override
    public void updateStatus(UUID id, boolean active) {
        rows.updateStatus(id, active);
    }

    @Override
    public void updateWorker(UUID id, UUID workerId) {
        rows.updateWorker(id, workerId);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockAdministratorChanges() {
        jdbc.query("select pg_advisory_xact_lock(?, ?)", result -> {
            result.next();
            return null;
        }, LOCK_NAMESPACE, ADMINISTRATORS_LOCK);
    }

    @Override
    public long countByRole(UserRole role) {
        return rows.countByRole(role);
    }

    @Override
    public long countActiveByRole(UserRole role) {
        return rows.countByRoleAndActiveTrue(role);
    }
}
